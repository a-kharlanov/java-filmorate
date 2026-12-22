package ru.yandex.practicum.filmorate.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Event;
import ru.yandex.practicum.filmorate.model.User;
import ru.yandex.practicum.filmorate.model.EventType;
import ru.yandex.practicum.filmorate.model.Operation;
import ru.yandex.practicum.filmorate.storage.event.EventStorage;
import ru.yandex.practicum.filmorate.storage.user.UserStorage;

import java.util.Collection;

@Slf4j
@Service
public class UserService {
    private final UserStorage userStorage;
    private final EventStorage eventStorage;

    public UserService(UserStorage userStorage, EventStorage eventStorage) {
        this.userStorage = userStorage;
        this.eventStorage = eventStorage;
    }

    public Collection<User> findAll() {
        return userStorage.findAll();
    }

    public User getById(long id) {
        return userStorage.findById(id)
                .orElseThrow(() -> {
                    log.warn("Пользователь с id = {} не найден", id);
                    return new NotFoundException("Пользователь с id = " + id + " не найден");
                });
    }

    public User create(User user) {
        log.info("Создание пользователя: {}", user);
        User created = userStorage.create(user);
        log.info("Пользователь создан, id = {}", created.getId());
        return created;
    }

    public User update(User newUser) {
        log.info("Обновление пользователя: {}", newUser);
        getById(newUser.getId());
        User updated = userStorage.update(newUser);
        log.info("Пользователь обновлён, id = {}", updated.getId());
        return updated;
    }

    @Transactional
    public void addFriend(long id, long friendId) {
        checkNotSelf(id, friendId);
        getById(id);
        getById(friendId);
        userStorage.addFriend(id, friendId);
        eventStorage.add(id, EventType.FRIEND, Operation.ADD, friendId);
        log.info("Пользователь {} добавил в друзья пользователя {}", id, friendId);
    }

    @Transactional
    public void removeFriend(long id, long friendId) {
        getById(id);
        getById(friendId);
        userStorage.removeFriend(id, friendId);
        eventStorage.add(id, EventType.FRIEND, Operation.REMOVE, friendId);
        log.info("Пользователь {} удалил из друзей пользователя {}", id, friendId);
    }

    public Collection<User> getFriends(long id) {
        getById(id);
        return userStorage.findFriends(id);
    }

    public Collection<User> getCommonFriends(long id, long otherId) {
        getById(id);
        getById(otherId);
        return userStorage.findCommonFriends(id, otherId);
    }

    public Collection<Event> getFeed(long id) {
        getById(id);
        return eventStorage.findByUserId(id);
    }

    private void checkNotSelf(long id, long friendId) {
        if (id == friendId) {
            log.warn("Пользователь {} пытается добавить в друзья самого себя", id);
            throw new ValidationException("Нельзя добавить в друзья самого себя");
        }
    }

    public void delete(long userId) {
        getById(userId);
        userStorage.delete(userId);
        log.info("Пользователь с id = {} удалён", userId);
    }
}
