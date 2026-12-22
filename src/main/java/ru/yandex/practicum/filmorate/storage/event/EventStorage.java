package ru.yandex.practicum.filmorate.storage.event;

import ru.yandex.practicum.filmorate.model.Event;
import ru.yandex.practicum.filmorate.model.EventType;
import ru.yandex.practicum.filmorate.model.Operation;

import java.util.Collection;

public interface EventStorage {
    void add(long userId, EventType eventType, Operation operation, long entityId);

    Collection<Event> findByUserId(long userId);
}
