package ru.yandex.practicum.filmorate.storage.event;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.model.Event;
import ru.yandex.practicum.filmorate.model.EventType;
import ru.yandex.practicum.filmorate.model.Operation;

import java.util.Collection;

@Repository
public class EventDbStorage implements EventStorage {
    private static final RowMapper<Event> MAPPER = (rs, rowNum) -> new Event(
            rs.getLong("event_id"),
            rs.getLong("created_at"),
            rs.getLong("user_id"),
            EventType.valueOf(rs.getString("event_type")),
            Operation.valueOf(rs.getString("operation")),
            rs.getLong("entity_id"));

    private final JdbcTemplate jdbc;

    public EventDbStorage(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void add(long userId, EventType eventType, Operation operation, long entityId) {
        jdbc.update("INSERT INTO events (created_at, user_id, event_type, operation, entity_id) "
                        + "VALUES (?, ?, ?, ?, ?)",
                System.currentTimeMillis(), userId, eventType.name(), operation.name(), entityId);
    }

    @Override
    public Collection<Event> findByUserId(long userId) {
        return jdbc.query("SELECT event_id, created_at, user_id, event_type, operation, entity_id "
                + "FROM events WHERE user_id = ? ORDER BY event_id", MAPPER, userId);
    }
}
