# Выпуск release-сборки

Приложение ставится на телефон напрямую из APK, магазины не нужны. Для обновления «поверх» с сохранением
данных все сборки должны быть подписаны одним и тем же ключом, поэтому ключ нужно создать один раз
и хранить в нескольких местах (если ключ потерян, придётся удалить приложение и потерять данные).

## 1. Создать ключ (один раз)

Android Studio: Build, Generate Signed App Bundle or APK, APK, Create new. Либо из консоли:

```
keytool -genkeypair -v -keystore kubstu-release.jks -alias kubstu -keyalg RSA -keysize 2048 -validity 10000
```

Файл `kubstu-release.jks` и пароли не коммитить. Скопировать файл и пароли в менеджер паролей
и на облачный диск.

## 2. Подключить ключ

Создать в корне проекта файл `keystore.properties` (он в `.gitignore`):

```
storeFile=C:/путь/к/kubstu-release.jks
storePassword=пароль_хранилища
keyAlias=kubstu
keyPassword=пароль_ключа
```

## 3. Собрать

`./gradlew assembleRelease` (или Build, Generate Signed App Bundle or APK, APK, release).
Готовый файл: `app/build/outputs/apk/release/app-release.apk`.

## 4. Проверить перед установкой

Release-сборка подписана и собирается без R8-сжатия (оно ломало запуск), но всё равно может отличаться от debug. Пройти:
запуск, смена вкладок, обновление, отметка пары, статистика, экзамены, будильники, виджет
(добавить заново), экспорт и импорт копии, смена группы, уведомление после пары.

## 5. Обновление

Перед каждым выпуском увеличить `versionCode` (и `versionName`) в `app/build.gradle.kts`.
Новый APK ставится поверх старого, данные сохраняются.
