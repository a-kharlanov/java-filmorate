package ru.yandex.practicum.filmorate.service;

import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Event;
import ru.yandex.practicum.filmorate.model.EventType;
import ru.yandex.practicum.filmorate.model.Operation;
import ru.yandex.practicum.filmorate.model.User;
import ru.yandex.practicum.filmorate.storage.event.EventDbStorage;
import ru.yandex.practicum.filmorate.storage.user.UserDbStorage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

@JdbcTest
@AutoConfigureTestDatabase
@Import({UserService.class, UserDbStorage.class, EventDbStorage.class})
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class EventFeedTest {
    private final UserService userService;

    private User newUser(String login) {
        User user = new User();
        user.setEmail(login + "@mail.ru");
        user.setLogin(login);
        return userService.create(user);
    }

    @Test
    void feedContainsOwnFriendEventsInOrder() {
        long user = newUser("first").getId();
        long friend = newUser("second").getId();

        userService.addFriend(user, friend);
        userService.removeFriend(user, friend);

        assertThat(userService.getFeed(user))
                .extracting(Event::getUserId, Event::getEventType, Event::getOperation, Event::getEntityId)
                .containsExactly(
                        tuple(user, EventType.FRIEND, Operation.ADD, friend),
                        tuple(user, EventType.FRIEND, Operation.REMOVE, friend));
        assertThat(userService.getFeed(friend)).isEmpty();
    }

    @Test
    void feedOfUnknownUserIsNotFound() {
        assertThatThrownBy(() -> userService.getFeed(999L))
                .isInstanceOf(NotFoundException.class);
    }
}
