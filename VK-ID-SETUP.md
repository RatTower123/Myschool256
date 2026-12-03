# VK ID для mySCHOOL

Этот проект использует GitHub Pages для сайта и Firebase Cloud Functions для безопасной проверки VK ID и выдачи Firebase Custom Token.

## Что уже предусмотрено

- VK ID не назначает роли.
- Новая VK-учётная запись создаёт заявку на привязку.
- Главный администратор подтверждает заявку и выбирает заранее созданный аккаунт mySCHOOL.
- Один VK ID нельзя привязать к двум аккаунтам; один аккаунт нельзя связать с двумя VK ID.
- Секреты и Firebase Admin SDK остаются только на сервере.

## Перед публикацией

1. Создайте Firestore Database в Firebase Console (если ещё не создана). Данные VK-привязок и заявок хранятся в Firestore, а правила `firestore.rules` закрывают прямой доступ браузерным клиентам.\n2. Убедитесь, что приложение VK ID разрешает домен `rattower123.github.io` и redirect URL:
   `https://rattower123.github.io/Myschool256/`
3. В Firebase Console включите Cloud Functions. Для развёртывания Functions проект Firebase может потребовать тариф Blaze и платёжный профиль. Не подключайте оплату без согласия владельца проекта/взрослого.
4. В Firebase Authentication найдите UID главного администратора. UID должен принадлежать только доверенному администратору.
5. Установите Firebase CLI, войдите в аккаунт владельца проекта и из корня репозитория выполните:
   `firebase use myschool-871fe`
6. Задайте серверный список UID администраторов:
   `firebase functions:secrets:set ADMIN_UIDS`
   Введите UID главного администратора. Несколько UID разделяются запятыми. Не помещайте этот список в HTML или GitHub.
7. Установите зависимости в каталоге `functions`:
   `npm install`
7. Разверните только функции:
   `firebase deploy --only functions`

## Важно о правилах базы данных

Существующий сайт читает и изменяет данные Realtime Database из браузера. До использования реальных данных учеников владелец Firebase должен проверить и ограничить Realtime Database Rules и Storage Rules. Открытые правила `.read: true` и `.write: true` недопустимы для персональных данных и журнала.

Не добавляйте VK client secret, Firebase Admin private key или список администраторских UID в HTML, GitHub Pages или публичные файлы.
