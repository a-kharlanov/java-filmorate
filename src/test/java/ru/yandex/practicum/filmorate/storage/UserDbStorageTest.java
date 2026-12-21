package ru.yandex.practicum.filmorate.storage;

import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import ru.yandex.practicum.filmorate.model.User;
import ru.yandex.practicum.filmorate.storage.user.UserDbStorage;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@JdbcTest
@AutoConfigureTestDatabase
@Import(UserDbStorage.class)
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class UserDbStorageTest {
    private final UserDbStorage userStorage;
    private final JdbcTemplate jdbc;

    private User newUser(String login) {
        User user = new User();
        user.setEmail(login + "@mail.ru");
        user.setLogin(login);
        user.setName("Имя " + login);
        user.setBirthday(LocalDate.of(1990, 1, 1));
        return userStorage.create(user);
    }

    private Boolean confirmed(long userId, long friendId) {
        List<Boolean> result = jdbc.queryForList(
                "SELECT confirmed FROM friendships WHERE user_id = ? AND friend_id = ?",
                Boolean.class, userId, friendId);
        return result.isEmpty() ? null : result.get(0);
    }

    @Test
    void createAndFindById() {
        User created = newUser("alice");

        Optional<User> found = userStorage.findById(created.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getEmail()).isEqualTo("alice@mail.ru");
        assertThat(found.get().getLogin()).isEqualTo("alice");
        assertThat(found.get().getName()).isEqualTo("Имя alice");
        assertThat(found.get().getBirthday()).isEqualTo(LocalDate.of(1990, 1, 1));
    }

    @Test
    void findByIdReturnsEmptyForUnknownId() {
        assertThat(userStorage.findById(9999)).isEmpty();
    }

    @Test
    void findAllReturnsCreatedUsers() {
        User first = newUser("first");
        User second = newUser("second");

        assertThat(userStorage.findAll()).extracting(User::getId)
                .contains(first.getId(), second.getId());
    }

    @Test
    void updateChangesFields() {
        User user = newUser("bob");
        user.setEmail("new@mail.ru");
        user.setLogin("bobby");
        user.setName("Боб");
        user.setBirthday(null);

        userStorage.update(user);

        User found = userStorage.findById(user.getId()).orElseThrow();
        assertThat(found.getEmail()).isEqualTo("new@mail.ru");
        assertThat(found.getLogin()).isEqualTo("bobby");
        assertThat(found.getName()).isEqualTo("Боб");
        assertThat(found.getBirthday()).isNull();
    }

    @Test
    void deleteRemovesUser() {
        User user = newUser("temp");

        userStorage.delete(user.getId());

        assertThat(userStorage.findById(user.getId())).isEmpty();
    }

    @Test
    void addFriendIsOneWayAndUnconfirmed() {
        User a = newUser("a");
        User b = newUser("b");

        userStorage.addFriend(a.getId(), b.getId());

        assertThat(userStorage.findFriends(a.getId())).extracting(User::getId).containsExactly(b.getId());
        assertThat(userStorage.findFriends(b.getId())).isEmpty();
        assertThat(confirmed(a.getId(), b.getId())).isFalse();
    }

    @Test
    void mutualAddFriendConfirmsFriendship() {
        User a = newUser("a");
        User b = newUser("b");

        userStorage.addFriend(a.getId(), b.getId());
        userStorage.addFriend(b.getId(), a.getId());

        assertThat(confirmed(a.getId(), b.getId())).isTrue();
        assertThat(confirmed(b.getId(), a.getId())).isTrue();
    }

    @Test
    void addFriendTwiceDoesNotDuplicate() {
        User a = newUser("a");
        User b = newUser("b");

        userStorage.addFriend(a.getId(), b.getId());
        userStorage.addFriend(a.getId(), b.getId());

        assertThat(userStorage.findFriends(a.getId())).hasSize(1);
    }

    @Test
    void removeFriendDeletesOnlyOneDirectionAndResetsConfirmation() {
        User a = newUser("a");
        User b = newUser("b");
        userStorage.addFriend(a.getId(), b.getId());
        userStorage.addFriend(b.getId(), a.getId());

        userStorage.removeFriend(a.getId(), b.getId());

        assertThat(userStorage.findFriends(a.getId())).isEmpty();
        assertThat(userStorage.findFriends(b.getId())).extracting(User::getId).containsExactly(a.getId());
        assertThat(confirmed(b.getId(), a.getId())).isFalse();
    }

    @Test
    void findCommonFriendsReturnsIntersection() {
        User a = newUser("a");
        User b = newUser("b");
        User common = newUser("common");
        User onlyA = newUser("onlyA");
        userStorage.addFriend(a.getId(), common.getId());
        userStorage.addFriend(b.getId(), common.getId());
        userStorage.addFriend(a.getId(), onlyA.getId());

        assertThat(userStorage.findCommonFriends(a.getId(), b.getId()))
                .extracting(User::getId)
                .containsExactly(common.getId());
    }

    @Test
    void createWithoutNameUsesLogin() {
        User user = new User();
        user.setEmail("noname@mail.ru");
        user.setLogin("noname");

        User created = userStorage.create(user);

        assertThat(userStorage.findById(created.getId()).orElseThrow().getName()).isEqualTo("noname");
    }

    @Test
    void updateWithBlankNameUsesLogin() {
        User user = newUser("blank");
        user.setName(" ");

        userStorage.update(user);

        assertThat(userStorage.findById(user.getId()).orElseThrow().getName()).isEqualTo("blank");
    }

    @Test
    void deleteCascadesFriendshipsAndLikes() {
        User user = newUser("alice");
        User friend = newUser("bob");
        userStorage.addFriend(user.getId(), friend.getId());
        userStorage.addFriend(friend.getId(), user.getId());

        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO films (name, description, release_date, duration, mpa_id) "
                            + "VALUES (?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, "F");
            ps.setString(2, "D");
            ps.setDate(3, Date.valueOf(LocalDate.of(2020, 1, 1)));
            ps.setInt(4, 90);
            ps.setInt(5, 1);
            return ps;
        }, keyHolder);
        long filmId = keyHolder.getKey().longValue();
        jdbc.update("INSERT INTO film_likes (film_id, user_id) VALUES (?, ?)", filmId, user.getId());

        userStorage.delete(user.getId());

        assertThat(userStorage.findById(user.getId())).isEmpty();
        Integer friendshipsCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM friendships WHERE user_id = ? OR friend_id = ?",
                Integer.class, user.getId(), user.getId());
        Integer likesCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM film_likes WHERE user_id = ?", Integer.class, user.getId());
        assertThat(friendshipsCount).isZero();
        assertThat(likesCount).isZero();
    }
}
