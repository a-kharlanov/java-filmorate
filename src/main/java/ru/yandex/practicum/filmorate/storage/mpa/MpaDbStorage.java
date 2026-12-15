package ru.yandex.practicum.filmorate.storage.mpa;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.model.Mpa;

import java.util.Collection;
import java.util.Optional;

@Repository
public class MpaDbStorage implements MpaStorage {
    private static final RowMapper<Mpa> MAPPER =
            (rs, rowNum) -> new Mpa(rs.getInt("id"), rs.getString("name"));

    private final JdbcTemplate jdbc;

    public MpaDbStorage(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Collection<Mpa> findAll() {
        return jdbc.query("SELECT id, name FROM mpa_ratings ORDER BY id", MAPPER);
    }

    @Override
    public Optional<Mpa> findById(int id) {
        return jdbc.query("SELECT id, name FROM mpa_ratings WHERE id = ?", MAPPER, id)
                .stream()
                .findFirst();
    }
}
