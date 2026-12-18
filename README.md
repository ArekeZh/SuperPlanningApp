# SuperPlanningApp

Планировщик на JavaFX и PostgreSQL. В приложении есть регистрация и вход, профиль, канбан-доски со списками и карточками, приглашения, уведомления, трекер привычек со статистикой и чат с Gemini. Ассистент может предложить доску со списками и задачами и запросит подтверждение перед записью.

Светлую или тёмную тему и падающий снег можно выбрать в разделе **Профиль и настройки → Оформление**. Выбор сохраняется между запусками.

## Быстрый запуск

1. Установите JDK 17 или новее и PostgreSQL. Проверьте JDK командой java -version. Если в терминале запускается другая версия, задайте JAVA_HOME с путём к нужному JDK.
2. Создайте базу `SuperPlanningApp2`. В pgAdmin откройте **Query Tool** для этой базы и выполните [database/schema.sql](database/schema.sql). Если `psql` доступен в терминале, схему можно загрузить командой ниже.
3. Скопируйте `.env.example` в `.env` в корне проекта и укажите свой `DB_PASSWORD`. Для другого сервера измените `DB_HOST`, `DB_PORT`, `DB_NAME` и `DB_USER`. Имя базы чувствительно к регистру.
4. Запустите приложение из корня проекта. Для нового экземпляра базы создайте аккаунт на экране входа.

```sh
psql -h localhost -U postgres -d SuperPlanningApp2 -v ON_ERROR_STOP=1 -f database/schema.sql
```

**Windows, PowerShell**

```powershell
Copy-Item .env.example .env
.\mvnw.cmd javafx:run
```

**macOS и Linux**

```sh
cp .env.example .env
sh ./mvnw javafx:run
```

Копируйте пример только при первом запуске. Если `.env` уже есть, редактируйте его. Maven Wrapper загрузит Maven и библиотеки при первом запуске. В IntelliJ IDEA откройте `pom.xml` как Maven-проект и запустите `HelloApplication` с рабочей папкой проекта.

Для Supabase укажите параметры **Session pooler** из своего проекта в `.env`. Для проверки сертификата задайте `DB_SSLMODE=verify-full` и `DB_SSLROOTCERT=database/supabase-ca.crt`. [Корневой сертификат Supabase](https://supabase-downloads.s3-ap-southeast-1.amazonaws.com/prod/ssl/prod-ca-2021.crt) приложен в каталоге `database`.

Для чата добавьте `GOOGLE_API_KEY` в `.env`. При необходимости выберите другую доступную модель через `GEMINI_MODEL`. Доски и привычки работают без ключа Gemini.

Для существующей базы повторно выполните [database/schema.sql](database/schema.sql) в pgAdmin или SQL Editor Supabase. Скрипт добавит необязательное поле срока к существующим карточкам и таблицу для функции «Запомнить меня».

## Код и тесты

- Основные экраны и навигация находятся в `src/main/java/com/example/superplanningapp`.
- Пакеты `account`, `db`, `trello`, `habits`, `ai` и `ui` содержат аккаунты, работу с БД, доски, трекер, ассистента и общие компоненты интерфейса.
- `List` и `Map` хранят доски, участников, уведомления и статистику привычек.
- `src/main/resources` содержит стили светлой и тёмной тем.

Запуск тестов в Windows — `.\mvnw.cmd test`. В macOS и Linux — `sh ./mvnw test`. Обычные тесты используют H2 и имитацию Gemini. Для проверки с реальным Gemini задайте `GEMINI_LIVE=1` и выполните `mvnw test -Dtest=GeminiLiveTest` через скрипт для своей ОС.

## Авторы и лицензия

[Arlan Zhakanov](https://github.com/ArekeZh), [Adilet](https://github.com/adyretoo). [MIT](LICENSE).
