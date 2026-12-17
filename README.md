## [REST API](http://localhost:8080/doc)

## Концепция:

- Spring Modulith
    - [Spring Modulith: достигли ли мы зрелости модульности](https://habr.com/ru/post/701984/)
    - [Introducing Spring Modulith](https://spring.io/blog/2022/10/21/introducing-spring-modulith)
    - [Spring Modulith - Reference documentation](https://docs.spring.io/spring-modulith/docs/current-SNAPSHOT/reference/html/)


- Есть 2 общие таблицы, на которых не fk
    - _Reference_ - справочник. Связь делаем по _code_ (по id нельзя, тк id привязано к окружению-конкретной базе)
    - _UserBelong_ - привязка юзеров с типом (owner, lead, ...) к объекту (таска, проект, спринт, ...). FK вручную будем
      проверять

## Аналоги

- https://java-source.net/open-source/issue-trackers

## Тестирование

- https://habr.com/ru/articles/259055/

## Чек-лист проекта JavaRush University

- [x] 1. Ознакомление с проектом и настройка локального запуска.
- [x] 2. Удаление интеграций VK и Яндекса.
- [x] 3. Внешняя конфигурация секретов через properties и переменные окружения. Старые значения в истории Git требуют проверки.
- [x] 4. Тесты на H2 с отдельным профилем DataSource.
- [x] 5. Тесты для GET и PUT в ProfileRestController.
- [x] 6. Загрузка файлов через java.nio.file.
- [x] 7. Добавление тегов задач через REST и сервис.
- [x] 8. Расчёт длительности разработки и тестирования и три записи ACTIVITY в changelog.sql.
- [x] 9. Dockerfile с Java 17.
- [x] 10. Docker Compose с PostgreSQL и Nginx. Проверено с отдельной тестовой БД и собранным JAR.
- [x] 11. Английская и украинская локализация главной страницы и шаблонов писем.
- [x] 12. Защищённые API-запросы и формы используют Bearer JWT. Для переходов между страницами служит отдельный JWT в HttpOnly cookie.

Итог проверки на Java 17 — 188 тестов прошли, без ошибок и пропусков. В отдельном стеке Compose проверены вход, профиль, доска, справочники, вложения и выход. Для проверки реальных OAuth-провайдеров и доставки писем нужны внешние сервисы. [Отчёт о проверке](diagnostics.md).

## Настройка окружения (Java 17)

Spring загружает `classpath:secrets.properties` через `spring.config.import`.
Храните значения в менеджере секретов и передавайте их процессу через переменные окружения.
В файлах проекта оставляйте только ссылки на переменные.

| Назначение | Обязательные переменные |
| --- | --- |
| PostgreSQL prod, `localhost:15432/jira` | `DB_USERNAME`, `DB_PASSWORD` |
| GitHub | `GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET` |
| Google | `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` |
| GitLab | `GITLAB_CLIENT_ID`, `GITLAB_CLIENT_SECRET` |
| SMTP | `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_AUTH`, `MAIL_STARTTLS` |
| Получатель тестовых писем | `TEST_MAIL` |
| Подпись JWT | `JWT_SECRET` (ключ в Base64, минимум 32 байта после декодирования) |

Для запуска приложения нужны доступ к PostgreSQL и настройки OAuth и почты.
Пример несекретных настроек для локального SMTP-сервера и скрытого ввода пароля в Bash

```bash
export MAIL_HOST=localhost MAIL_PORT=1025 MAIL_AUTH=false MAIL_STARTTLS=false
export MAIL_USERNAME=sender@example.invalid TEST_MAIL=recipient@example.invalid
read -rsp 'DB_PASSWORD> ' DB_PASSWORD && export DB_PASSWORD
```

После настройки окружения запустите приложение командой
`mvn spring-boot:run -Dspring-boot.run.profiles=prod`.

Команда `mvn verify` на Java 17 запускает тесты с профилем `test` и H2 в памяти.
Для тестов не нужны PostgreSQL, контейнер или переменные окружения с секретами.
При изменении схемы обновляйте также тестовый Liquibase changelog
`src/test/resources/db/changelog-h2.sql`.

## Время разработки и тестирования

`TaskService.getDevelopmentDuration(Task task)` вычисляет время от `in_progress` до `ready_for_review`. `TaskService.getTestingDuration(Task task)` вычисляет время от `ready_for_review` до `done`, включая промежуточные этапы. `GET /api/tasks/{id}/durations` возвращает результаты в секундах. Закрытые пары суммируются. Повтор начала сохраняет первое время, а неполные пары и записи без статуса или времени пропускаются. При одинаковом времени порядок определяется по ID записи.

Для демонстрации на **новой тестовой БД** добавьте `?options=-c%20jirarush.duration_example%3Don` к JDBC URL перед первым запуском Liquibase. Changeset создаст отдельный проект, задачу, отключённого автора и три события: `in_progress`, `ready_for_review`, `done`. Ожидаемый результат — 7200 и 1800 секунд. По умолчанию миграция не добавляет демонстрационные данные.

## Запуск в Docker Compose

1. Создайте в корне проекта локальный файл `.env` и задайте в нём переменные из таблицы выше. Файл игнорируется Git и исключён из контекста сборки.
2. Соберите и запустите приложение, PostgreSQL и Nginx.

   ```bash
   docker compose config --quiet
   docker compose up -d --build --wait
   docker compose ps
   ```

3. Откройте [JiraRush](http://localhost:8080/) или [документацию API](http://localhost:8080/doc). PostgreSQL доступен приложению внутри сети Compose по адресу `db:5432`. Сборке нужен доступ к реестру контейнеров и репозиториям Maven.

Для остановки используйте `docker compose stop`. Данные PostgreSQL и вложения хранятся в именованных томах `jira-db-data` и `jira-attachments`.
