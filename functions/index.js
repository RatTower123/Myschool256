const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const { setGlobalOptions } = require("firebase-functions/v2");
const admin = require("firebase-admin");

admin.initializeApp();
setGlobalOptions({ region: "europe-west1" });

const ADMIN_UIDS = defineSecret("ADMIN_UIDS");
const VK_APP_ID = "54940506";
const db = admin.database();
const firestore = admin.firestore();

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
  const user = data.user || data;
  const id = String(user.user_id || user.id || "");
  if (!/^\d{1,30}$/.test(id)) {
    throw new HttpsError("unauthenticated", "Не удалось проверить профиль VK ID.");
  }

  const firstName = String(user.first_name || "").slice(0, 80);
  const lastName = String(user.last_name || "").slice(0, 80);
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
  const bindingSnap = await firestore.collection("vkBindings").doc(vk.id).get();

  if (!bindingSnap.exists()) {
    const requestRef = firestore.collection("vkLinkRequests").doc(vk.id);
    const old = await requestRef.get();
    const oldData = old.data() || {};
    await requestRef.set({
      vkId: vk.id,
      displayName: vk.displayName,
      status: oldData.status === "rejected" ? "pending" : (oldData.status || "pending"),
      createdAt: oldData.createdAt || Date.now(),
      updatedAt: Date.now()
    });
    return { status: "pending" };
  }

  const uid = bindingSnap.data()?.uid;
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
  const snap = await firestore.collection("vkLinkRequests").where("status", "==", "pending").get();
  return {
    requests: snap.docs.map(doc => {
      const value = doc.data();
      return {
        vkId: doc.id,
        displayName: String(value.displayName || "Пользователь VK").slice(0, 120),
        createdAt: Number(value.createdAt || 0)
      };
    })
  };
});

exports.approveVkLinkRequest = onCall({ secrets: [ADMIN_UIDS] }, async (request) => {
  requireAdmin(request);
  const vkId = String(request.data?.vkId || "");
  const uid = String(request.data?.uid || "");
  if (!/^\d{1,30}$/.test(vkId) || !uid || uid.length > 128) {
    throw new HttpsError("invalid-argument", "Проверьте выбранную заявку и аккаунт.");
  }

  const requestRef = firestore.collection("vkLinkRequests").doc(vkId);
  const bindingRef = firestore.collection("vkBindings").doc(vkId);
  const userRef = db.ref(`users/${uid}`);
  const userSnap = await userRef.get();
  if (!userSnap.exists()) {
    throw new HttpsError("not-found", "Сначала создай аккаунт пользователя и назначь ему роль.");
  }

  await firestore.runTransaction(async transaction => {
    const requestSnap = await transaction.get(requestRef);
    if (!requestSnap.exists || requestSnap.data().status !== "pending") {
      throw new HttpsError("not-found", "Заявка уже обработана или не найдена.");
    }
    const bindingSnap = await transaction.get(bindingRef);
    if (bindingSnap.exists) {
      throw new HttpsError("already-exists", "Этот VK ID уже привязан.");
    }
    const duplicateQuery = firestore.collection("vkBindings").where("uid", "==", uid).limit(1);
    const duplicateSnap = await transaction.get(duplicateQuery);
    if (!duplicateSnap.empty) {
      throw new HttpsError("already-exists", "К этому аккаунту уже привязан другой VK ID.");
    }
    transaction.set(bindingRef, { uid, linkedAt: Date.now(), linkedBy: request.auth.uid });
    transaction.update(requestRef, {
      status: "approved",
      approvedAt: Date.now(),
      approvedBy: request.auth.uid,
      linkedUid: uid
    });
  });
  await userRef.update({ vkId });
  return { success: true };
});

exports.rejectVkLinkRequest = onCall({ secrets: [ADMIN_UIDS] }, async (request) => {
  requireAdmin(request);
  const vkId = String(request.data?.vkId || "");
  if (!/^\d{1,30}$/.test(vkId)) {
    throw new HttpsError("invalid-argument", "Некорректный идентификатор VK.");
  }
  const requestRef = firestore.collection("vkLinkRequests").doc(vkId);
  const snap = await requestRef.get();
  if (!snap.exists || snap.data().status !== "pending") {
    throw new HttpsError("not-found", "Заявка уже обработана или не найдена.");
  }
  await requestRef.update({
    status: "rejected",
    rejectedAt: Date.now(),
    rejectedBy: request.auth.uid
  });
  return { success: true };
});


// Заявки на создание независимого пространства школы. Доступ к данным других школ не выдаётся.
exports.submitSchoolRequest = onCall(async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "Войдите в mySCHOOL, чтобы отправить заявку.");
  const clean = (v, max) => String(v || "").trim().slice(0, max);
  const schoolName = clean(request.data?.schoolName, 160);
  const city = clean(request.data?.city, 100);
  const contactName = clean(request.data?.contactName, 120);
  const contactEmail = clean(request.data?.contactEmail, 180).toLowerCase();
  const note = clean(request.data?.note, 700);
  if (!schoolName || !city || !contactName || !/^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$/.test(contactEmail)) {
    throw new HttpsError("invalid-argument", "Заполните корректно название школы, город, ФИО и электронную почту.");
  }
  const existing = await firestore.collection("schoolRequests").where("ownerUid", "==", request.auth.uid).where("status", "==", "pending").limit(1).get();
  if (!existing.empty) throw new HttpsError("already-exists", "У вас уже есть заявка, ожидающая рассмотрения.");
  const ref = await firestore.collection("schoolRequests").add({
    schoolName, city, contactName, contactEmail, note,
    ownerUid: request.auth.uid, status: "pending",
    createdAt: Date.now()
  });
  return { success: true, requestId: ref.id };
});

exports.listSchoolRequests = onCall({ secrets: [ADMIN_UIDS] }, async (request) => {
  requireAdmin(request);
  const snap = await firestore.collection("schoolRequests").where("status", "==", "pending").orderBy("createdAt", "desc").get();
  return { requests: snap.docs.map(doc => ({ id: doc.id, ...doc.data() })) };
});

exports.approveSchoolRequest = onCall({ secrets: [ADMIN_UIDS] }, async (request) => {
  requireAdmin(request);
  const requestId = String(request.data?.requestId || "");
  if (!/^[A-Za-z0-9_-]{10,100}$/.test(requestId)) throw new HttpsError("invalid-argument", "Некорректная заявка.");
  const requestRef = firestore.collection("schoolRequests").doc(requestId);
  let schoolId = "";
  await firestore.runTransaction(async tx => {
    const snap = await tx.get(requestRef);
    if (!snap.exists || snap.data().status !== "pending") throw new HttpsError("not-found", "Заявка уже обработана или не найдена.");
    const data = snap.data();
    const schoolRef = firestore.collection("schools").doc();
    schoolId = schoolRef.id;
    tx.create(schoolRef, {
      schoolId, name: data.schoolName, city: data.city,
      ownerUid: data.ownerUid, status: "approved_setup_required",
      createdAt: Date.now(), createdBy: request.auth.uid
    });
    tx.update(requestRef, { status: "approved", schoolId, approvedAt: Date.now(), approvedBy: request.auth.uid });
  });
  return { success: true, schoolId, accessEnabled: false };
});

exports.rejectSchoolRequest = onCall({ secrets: [ADMIN_UIDS] }, async (request) => {
  requireAdmin(request);
  const requestId = String(request.data?.requestId || "");
  if (!/^[A-Za-z0-9_-]{10,100}$/.test(requestId)) throw new HttpsError("invalid-argument", "Некорректная заявка.");
  const ref = firestore.collection("schoolRequests").doc(requestId);
  const snap = await ref.get();
  if (!snap.exists || snap.data().status !== "pending") throw new HttpsError("not-found", "Заявка уже обработана или не найдена.");
  await ref.update({ status: "rejected", rejectedAt: Date.now(), rejectedBy: request.auth.uid });
  return { success: true };
});
