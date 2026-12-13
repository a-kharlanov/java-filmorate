package ru.yandex.practicum.filmorate.storage.user;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.filmorate.model.User;

import java.sql.Date;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;

@Repository
public class UserDbStorage implements UserStorage {
    private static final String SELECT_USERS = "SELECT u.id, u.email, u.login, u.name, u.birthday FROM users u";

    private static final RowMapper<User> MAPPER = (rs, rowNum) -> {
        User user = new User();
        user.setId(rs.getLong("id"));
        user.setEmail(rs.getString("email"));
        user.setLogin(rs.getString("login"));
        user.setName(rs.getString("name"));
        Date birthday = rs.getDate("birthday");
        user.setBirthday(birthday == null ? null : birthday.toLocalDate());
        return user;
    };

    private final JdbcTemplate jdbc;

    public UserDbStorage(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Collection<User> findAll() {
        return jdbc.query(SELECT_USERS + " ORDER BY u.id", MAPPER);
    }

    @Override
    public Optional<User> findById(long id) {
        return jdbc.query(SELECT_USERS + " WHERE u.id = ?", MAPPER, id)
                .stream()
                .findFirst();
    }

    @Override
    public User create(User user) {
        fillNameIfEmpty(user);
        long id = new SimpleJdbcInsert(jdbc)
                .withTableName("users")
                .usingGeneratedKeyColumns("id")
                .executeAndReturnKey(new MapSqlParameterSource()
                        .addValue("email", user.getEmail())
                        .addValue("login", user.getLogin())
                        .addValue("name", user.getName())
                        .addValue("birthday", toSqlDate(user.getBirthday())))
                .longValue();
        user.setId(id);
        return user;
    }

    @Override
    public User update(User user) {
        fillNameIfEmpty(user);
        jdbc.update("UPDATE users SET email = ?, login = ?, name = ?, birthday = ? WHERE id = ?",
                user.getEmail(), user.getLogin(), user.getName(), toSqlDate(user.getBirthday()), user.getId());
        return user;
    }

    @Override
    public void delete(long id) {
        jdbc.update("DELETE FROM users WHERE id = ?", id);
    }

    @Override
    @Transactional
    public void addFriend(long userId, long friendId) {
        Integer reverse = jdbc.queryForObject(
                "SELECT COUNT(*) FROM friendships WHERE user_id = ? AND friend_id = ?",
                Integer.class, friendId, userId);
        boolean confirmed = reverse != null && reverse > 0;
        jdbc.update("DELETE FROM friendships WHERE user_id = ? AND friend_id = ?", userId, friendId);
        jdbc.update("INSERT INTO friendships (user_id, friend_id, confirmed) VALUES (?, ?, ?)",
                userId, friendId, confirmed);
        if (confirmed) {
            jdbc.update("UPDATE friendships SET confirmed = TRUE WHERE user_id = ? AND friend_id = ?",
                    friendId, userId);
        }
    }

    @Override
    @Transactional
    public void removeFriend(long userId, long friendId) {
        jdbc.update("DELETE FROM friendships WHERE user_id = ? AND friend_id = ?", userId, friendId);
        jdbc.update("UPDATE friendships SET confirmed = FALSE WHERE user_id = ? AND friend_id = ?",
                friendId, userId);
    }

    @Override
    public Collection<User> findFriends(long userId) {
        return jdbc.query(SELECT_USERS
                + " JOIN friendships f ON f.friend_id = u.id WHERE f.user_id = ? ORDER BY u.id",
                MAPPER, userId);
    }

    @Override
    public Collection<User> findCommonFriends(long userId, long otherId) {
        return jdbc.query(SELECT_USERS
                + " JOIN friendships f1 ON f1.friend_id = u.id AND f1.user_id = ?"
                + " JOIN friendships f2 ON f2.friend_id = u.id AND f2.user_id = ?"
                + " ORDER BY u.id",
                MAPPER, userId, otherId);
    }

    private static void fillNameIfEmpty(User user) {
        if (user.getName() == null || user.getName().isBlank()) {
            user.setName(user.getLogin());
        }
    }

    private static Date toSqlDate(LocalDate date) {
        return date == null ? null : Date.valueOf(date);
    }
}
