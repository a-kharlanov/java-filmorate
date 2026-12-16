# java-filmorate

Бэкенд сервиса Filmorate: фильмы, пользователи, лайки, дружба, жанры и рейтинги MPA.
Данные хранятся во встроенной базе H2: в рабочем режиме в файле `./db/filmorate`, в тестах в памяти.

## Запуск

```bash
mvn spring-boot:run       # таблицы и справочники создаются из schema.sql и data.sql
mvn test                  # тесты идут на H2 в памяти
```

## Схема базы данных

![ER-диаграмма Filmorate](docs/er-diagram.png)

Исходник диаграммы: [docs/er-diagram.dot](docs/er-diagram.dot). Скрипты: [schema.sql](src/main/resources/schema.sql), [data.sql](src/main/resources/data.sql).

```mermaid
erDiagram
    mpa_ratings ||--o{ films : "рейтинг"
    films ||--o{ film_genres : ""
    genres ||--o{ film_genres : ""
    films ||--o{ film_likes : ""
    users ||--o{ film_likes : ""
    users ||--o{ friendships : "user_id (кто добавил)"
    users ||--o{ friendships : "friend_id (кого добавили)"
    films ||--o{ film_directors : ""
    directors ||--o{ film_directors : ""

    mpa_ratings { int id PK  varchar name }
    genres { int id PK  varchar name }
    films {
        bigint id PK
        varchar name
        varchar description
        date release_date
        int duration
        int mpa_id FK
    }
    film_genres { bigint film_id PK,FK  int genre_id PK,FK }
    users {
        bigint id PK
        varchar email
        varchar login
        varchar name
        date birthday
    }
    film_likes { bigint film_id PK,FK  bigint user_id PK,FK }
    friendships { bigint user_id PK,FK  bigint friend_id PK,FK  boolean confirmed }
```

### Пояснение к схеме

- **films** — фильмы. Рейтинг MPA хранится ссылкой `mpa_id` на справочник **mpa_ratings** (G, PG, PG-13, R, NC-17), связь «один ко многим».
- **genres** и **film_genres** — жанры и связь «многие ко многим» с фильмами. Один фильм может иметь несколько жанров, а в одном столбце нескольких значений нет (1НФ).
- **users** — пользователи.
- **film_likes** — лайки: пара (фильм, пользователь), составной первичный ключ не даёт поставить два лайка от одного пользователя.
- **friendships** — дружба односторонняя: строка `(user_id, friend_id)` значит, что `user_id` добавил `friend_id` в друзья. Статус хранится в `confirmed`: `FALSE` — заявка не подтверждена, `TRUE` — подтверждена (когда `friend_id` добавил `user_id` в ответ, обе строки получают `TRUE`).
- Все неключевые атрибуты зависят только от первичного ключа своей таблицы (3НФ): названия жанров и рейтингов вынесены в справочники, а не дублируются в фильмах.

### Примеры запросов

Все фильмы (жанры подгружаются отдельным запросом по списку id):

```sql
SELECT f.id, f.name, f.description, f.release_date, f.duration, f.mpa_id, m.name AS mpa_name
FROM films f
LEFT JOIN mpa_ratings m ON m.id = f.mpa_id
ORDER BY f.id;

SELECT fg.film_id, g.id, g.name
FROM film_genres fg
JOIN genres g ON g.id = fg.genre_id
WHERE fg.film_id IN (1, 2, 3)
ORDER BY g.id;
```

Топ-N самых популярных фильмов (по числу лайков):

```sql
SELECT f.id, f.name, COUNT(l.user_id) AS likes
FROM films f
LEFT JOIN film_likes l ON l.film_id = f.id
GROUP BY f.id, f.name
ORDER BY likes DESC, f.id
LIMIT 10;
```

Все пользователи:

```sql
SELECT id, email, login, name, birthday FROM users ORDER BY id;
```

Поставить и убрать лайк:

```sql
INSERT INTO film_likes (film_id, user_id) VALUES (1, 2);
DELETE FROM film_likes WHERE film_id = 1 AND user_id = 2;
```

Пользователь 1 отправляет заявку в друзья пользователю 2 (односторонняя связь, не подтверждена):

```sql
INSERT INTO friendships (user_id, friend_id, confirmed) VALUES (1, 2, FALSE);
```

Пользователь 2 принимает заявку, добавляя 1 в ответ (обе строки подтверждаются):

```sql
INSERT INTO friendships (user_id, friend_id, confirmed) VALUES (2, 1, TRUE);
UPDATE friendships SET confirmed = TRUE WHERE user_id = 1 AND friend_id = 2;
```

Друзья пользователя 1:

```sql
SELECT u.*
FROM users u
JOIN friendships f ON f.friend_id = u.id
WHERE f.user_id = 1;
```

Общие друзья пользователей 1 и 2:

```sql
SELECT u.*
FROM users u
JOIN friendships f1 ON f1.friend_id = u.id AND f1.user_id = 1
JOIN friendships f2 ON f2.friend_id = u.id AND f2.user_id = 2;
```

## API

| Метод | URL                                                           | Описание |
|---|---------------------------------------------------------------|---|
| GET / POST / PUT | `/films`, `/films/{id}`                                       | фильмы (в теле: `mpa: {id}`, `genres: [{id}]`) |
| PUT / DELETE | `/films/{id}/like/{userId}`                                   | поставить / убрать лайк |
| GET | `/films/popular?count=10`                                     | популярные фильмы |
| GET / POST / PUT | `/users`, `/users/{id}`                                       | пользователи |
| PUT / DELETE | `/users/{id}/friends/{friendId}`                              | добавить / удалить друга (односторонняя связь) |
| GET | `/users/{id}/friends`, `/users/{id}/friends/common/{otherId}` | друзья, общие друзья |
| GET | `/genres`, `/genres/{id}`                                     | жанры |
| GET | `/mpa`, `/mpa/{id}`                                           | рейтинги MPA (американская система) |
| GET | `/films/director/{directorId}?sortBy=year\|likes`             | фильмы режиссёра (по году / по лайкам) |
| GET / POST / PUT / DELETE | `/directors`, `/directors/{id}`                               | режиссёры |
