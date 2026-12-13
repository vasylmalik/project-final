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

Список выполненных задач:
...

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
