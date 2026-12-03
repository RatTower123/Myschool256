const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const { setGlobalOptions } = require("firebase-functions/v2");
const admin = require("firebase-admin");

admin.initializeApp();
setGlobalOptions({ region: "europe-west1" });

const ADMIN_UIDS = defineSecret("ADMIN_UIDS");
const VK_APP_ID = "54940506";
const db = admin.database();

async function getVkUser(accessToken) {
  if (typeof accessToken !== "string" || accessToken.length < 20 || accessToken.length > 10000) {
    throw new HttpsError("invalid-argument", "Некорректный ответ VK ID.");
  }

  const response = await fetch(
    `https://id.vk.ru/oauth2/user_info?client_id=${encodeURIComponent(VK_APP_ID)}`,
    {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: new URLSearchParams({ access_token: accessToken })
    }
  );

  if (!response.ok) {
    throw new HttpsError("unauthenticated", "VK ID не подтвердил авторизацию. Попробуйте войти ещё раз.");
  }

  const data = await response.json();
  const id = String(data.user_id || data.user?.user_id || "");
  if (!/^\d{1,30}$/.test(id)) {
    throw new HttpsError("unauthenticated", "Не удалось проверить профиль VK ID.");
  }

  const firstName = String(data.first_name || "").slice(0, 80);
  const lastName = String(data.last_name || "").slice(0, 80);
  return {
    id,
    displayName: [firstName, lastName].filter(Boolean).join(" ") || "Пользователь VK"
  };
}

function requireAdmin(request) {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Требуется вход администратора.");
  }
  const allowed = (ADMIN_UIDS.value() || "").split(",").map(x => x.trim()).filter(Boolean);
  if (!allowed.includes(request.auth.uid)) {
    throw new HttpsError("permission-denied", "Подтверждать привязки может только главный администратор.");
  }
}

exports.loginWithVk = onCall(async (request) => {
  const vk = await getVkUser(request.data?.accessToken);
  const bindingSnap = await db.ref(`vkBindings/${vk.id}`).get();

  if (!bindingSnap.exists()) {
    const requestRef = db.ref(`vkLinkRequests/${vk.id}`);
    const old = await requestRef.get();
    await requestRef.set({
      vkId: vk.id,
      displayName: vk.displayName,
      status: old.child("status").val() === "rejected" ? "pending" : (old.child("status").val() || "pending"),
      createdAt: old.child("createdAt").val() || Date.now(),
      updatedAt: Date.now()
    });
    return { status: "pending" };
  }

  const uid = bindingSnap.val()?.uid;
  if (typeof uid !== "string" || !uid) {
    throw new HttpsError("failed-precondition", "Привязка VK ID повреждена. Обратитесь к администратору.");
  }

  const profileSnap = await db.ref(`users/${uid}`).get();
  const profile = profileSnap.val();
  if (!profile || profile.role === "pending") {
    return { status: "awaiting-admin" };
  }

  const customToken = await admin.auth().createCustomToken(uid);
  return { status: "authorized", customToken };
});

exports.listVkLinkRequests = onCall({ secrets: [ADMIN_UIDS] }, async (request) => {
  requireAdmin(request);
  const snap = await db.ref("vkLinkRequests").get();
  const rows = snap.val() || {};
  return {
    requests: Object.entries(rows)
      .filter(([, value]) => value && value.status === "pending")
      .map(([vkId, value]) => ({
        vkId,
        displayName: String(value.displayName || "Пользователь VK").slice(0, 120),
        createdAt: Number(value.createdAt || 0)
      }))
  };
});

exports.approveVkLinkRequest = onCall({ secrets: [ADMIN_UIDS] }, async (request) => {
  requireAdmin(request);
  const vkId = String(request.data?.vkId || "");
  const uid = String(request.data?.uid || "");
  if (!/^\d{1,30}$/.test(vkId) || !uid || uid.length > 128) {
    throw new HttpsError("invalid-argument", "Проверьте выбранную заявку и аккаунт.");
  }

  const requestRef = db.ref(`vkLinkRequests/${vkId}`);
  const requestSnap = await requestRef.get();
  if (!requestSnap.exists() || requestSnap.child("status").val() !== "pending") {
    throw new HttpsError("not-found", "Заявка уже обработана или не найдена.");
  }

  const userRef = db.ref(`users/${uid}`);
  const userSnap = await userRef.get();
  if (!userSnap.exists()) {
    throw new HttpsError("not-found", "Сначала создай аккаунт пользователя и назначь ему роль.");
  }

  const existing = await db.ref(`vkBindings/${vkId}`).get();
  if (existing.exists()) {
    throw new HttpsError("already-exists", "Этот VK ID уже привязан.");
  }

  const allBindings = await db.ref("vkBindings").get();
  const duplicate = Object.values(allBindings.val() || {}).some(value => value && value.uid === uid);
  if (duplicate) {
    throw new HttpsError("already-exists", "К этому аккаунту уже привязан другой VK ID.");
  }

  const updates = {};
  updates[`vkBindings/${vkId}`] = { uid, linkedAt: Date.now(), linkedBy: request.auth.uid };
  updates[`users/${uid}/vkId`] = vkId;
  updates[`vkLinkRequests/${vkId}/status`] = "approved";
  updates[`vkLinkRequests/${vkId}/approvedAt`] = Date.now();
  updates[`vkLinkRequests/${vkId}/approvedBy`] = request.auth.uid;
  await db.ref().update(updates);
  return { success: true };
});

exports.rejectVkLinkRequest = onCall({ secrets: [ADMIN_UIDS] }, async (request) => {
  requireAdmin(request);
  const vkId = String(request.data?.vkId || "");
  if (!/^\d{1,30}$/.test(vkId)) {
    throw new HttpsError("invalid-argument", "Некорректный идентификатор VK.");
  }
  const requestRef = db.ref(`vkLinkRequests/${vkId}`);
  const snap = await requestRef.get();
  if (!snap.exists() || snap.child("status").val() !== "pending") {
    throw new HttpsError("not-found", "Заявка уже обработана или не найдена.");
  }
  await requestRef.update({
    status: "rejected",
    rejectedAt: Date.now(),
    rejectedBy: request.auth.uid
  });
  return { success: true };
});
