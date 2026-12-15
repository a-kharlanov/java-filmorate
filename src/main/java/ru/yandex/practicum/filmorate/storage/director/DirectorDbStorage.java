package ru.yandex.practicum.filmorate.storage.director;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.model.Director;

import java.util.Collection;
import java.util.Optional;

@Repository
public class DirectorDbStorage implements DirectorStorage {
    private static final String SELECT_DIRECTORS = "SELECT id, name FROM directors";

    private static final RowMapper<Director> MAPPER =
            (rs, rowNum) -> new Director(rs.getLong("id"), rs.getString("name"));

    private final JdbcTemplate jdbc;

    public DirectorDbStorage(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Collection<Director> findAll() {
        return jdbc.query(SELECT_DIRECTORS + " ORDER BY id", MAPPER);
    }

    @Override
    public Optional<Director> findById(long id) {
        return jdbc.query(SELECT_DIRECTORS + " WHERE id = ?", MAPPER, id)
                .stream()
                .findFirst();
    }

    @Override
    public Director create(Director director) {
        long id = new SimpleJdbcInsert(jdbc)
                .withTableName("directors")
                .usingGeneratedKeyColumns("id")
                .executeAndReturnKey(new MapSqlParameterSource().addValue("name", director.getName()))
                .longValue();
        director.setId(id);
        return director;
    }

    @Override
    public Director update(Director director) {
        jdbc.update("UPDATE directors SET name = ? WHERE id = ?", director.getName(), director.getId());
        return director;
    }

    @Override
    public void delete(long id) {
        jdbc.update("DELETE FROM directors WHERE id = ?", id);
    }
}