package ru.yandex.practicum.filmorate.storage.film;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.model.Mpa;

import java.sql.Date;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Repository
public class FilmDbStorage implements FilmStorage {
    private static final String SELECT_FILMS =
            "SELECT f.id, f.name, f.description, f.release_date, f.duration, f.mpa_id, m.name AS mpa_name "
                    + "FROM films f LEFT JOIN mpa_ratings m ON m.id = f.mpa_id";

    private static final RowMapper<Film> MAPPER = (rs, rowNum) -> {
        Film film = new Film();
        film.setId(rs.getLong("id"));
        film.setName(rs.getString("name"));
        film.setDescription(rs.getString("description"));
        film.setReleaseDate(rs.getDate("release_date").toLocalDate());
        film.setDuration(rs.getInt("duration"));
        int mpaId = rs.getInt("mpa_id");
        if (!rs.wasNull()) {
            film.setMpa(new Mpa(mpaId, rs.getString("mpa_name")));
        }
        return film;
    };

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;

    public FilmDbStorage(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.namedJdbc = new NamedParameterJdbcTemplate(jdbc);
    }

    @Override
    public Collection<Film> findAll() {
        List<Film> films = jdbc.query(SELECT_FILMS + " ORDER BY f.id", MAPPER);
        return withGenres(films);
    }

    @Override
    public Optional<Film> findById(long id) {
        List<Film> films = jdbc.query(SELECT_FILMS + " WHERE f.id = ?", MAPPER, id);
        return withGenres(films).stream().findFirst();
    }

    @Override
    @Transactional
    public Film create(Film film) {
        checkMpaAndGenresExist(film);
        long id = new SimpleJdbcInsert(jdbc)
                .withTableName("films")
                .usingGeneratedKeyColumns("id")
                .executeAndReturnKey(new MapSqlParameterSource()
                        .addValue("name", film.getName())
                        .addValue("description", film.getDescription())
                        .addValue("release_date", Date.valueOf(film.getReleaseDate()))
                        .addValue("duration", film.getDuration())
                        .addValue("mpa_id", film.getMpa() == null ? null : film.getMpa().getId()))
                .longValue();
        saveGenres(id, film.getGenres());
        return findById(id).orElseThrow();
    }

    @Override
    @Transactional
    public Film update(Film film) {
        checkMpaAndGenresExist(film);
        jdbc.update("UPDATE films SET name = ?, description = ?, release_date = ?, duration = ?, mpa_id = ? "
                        + "WHERE id = ?",
                film.getName(), film.getDescription(), Date.valueOf(film.getReleaseDate()), film.getDuration(),
                film.getMpa() == null ? null : film.getMpa().getId(), film.getId());
        jdbc.update("DELETE FROM film_genres WHERE film_id = ?", film.getId());
        saveGenres(film.getId(), film.getGenres());
        return findById(film.getId()).orElseThrow();
    }

    @Override
    public void delete(long id) {
        jdbc.update("DELETE FROM films WHERE id = ?", id);
    }

    @Override
    @Transactional
    public void addLike(long filmId, long userId) {
        jdbc.update("INSERT INTO film_likes (film_id, user_id) "
                + "SELECT ?, ? WHERE NOT EXISTS (SELECT 1 FROM film_likes WHERE film_id = ? AND user_id = ?)",
                filmId, userId, filmId, userId);
    }

    @Override
    public void removeLike(long filmId, long userId) {
        jdbc.update("DELETE FROM film_likes WHERE film_id = ? AND user_id = ?", filmId, userId);
    }

    @Override
    public Collection<Film> findPopular(int count) {
        List<Film> films = jdbc.query(SELECT_FILMS
                + " LEFT JOIN film_likes l ON l.film_id = f.id"
                + " GROUP BY f.id, f.name, f.description, f.release_date, f.duration, f.mpa_id, m.name"
                + " ORDER BY COUNT(l.user_id) DESC, f.id"
                + " LIMIT ?", MAPPER, count);
        return withGenres(films);
    }

    private void checkMpaAndGenresExist(Film film) {
        if (film.getMpa() != null) {
            Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM mpa_ratings WHERE id = ?",
                    Integer.class, film.getMpa().getId());
            if (count == null || count == 0) {
                throw new NotFoundException("Рейтинг MPA с id = " + film.getMpa().getId() + " не найден");
            }
        }
        if (film.getGenres() != null && !film.getGenres().isEmpty()) {
            Set<Integer> ids = film.getGenres().stream().map(Genre::getId).collect(Collectors.toSet());
            Integer count = namedJdbc.queryForObject("SELECT COUNT(*) FROM genres WHERE id IN (:ids)",
                    new MapSqlParameterSource("ids", ids), Integer.class);
            if (count == null || count != ids.size()) {
                throw new NotFoundException("Один или несколько жанров не найдены: " + ids);
            }
        }
    }

    private void saveGenres(long filmId, Collection<Genre> genres) {
        if (genres == null || genres.isEmpty()) {
            return;
        }
        jdbc.batchUpdate("INSERT INTO film_genres (film_id, genre_id) VALUES (?, ?)",
                genres.stream()
                        .map(genre -> new Object[]{filmId, genre.getId()})
                        .toList());
    }

    private List<Film> withGenres(List<Film> films) {
        if (films.isEmpty()) {
            return films;
        }
        Map<Long, Film> byId = films.stream()
                .collect(Collectors.toMap(Film::getId, Function.identity()));
        namedJdbc.query("SELECT fg.film_id, g.id, g.name FROM film_genres fg "
                        + "JOIN genres g ON g.id = fg.genre_id "
                        + "WHERE fg.film_id IN (:ids) ORDER BY g.id",
                new MapSqlParameterSource("ids", byId.keySet()),
                rs -> {
                    byId.get(rs.getLong("film_id"))
                            .getGenres()
                            .add(new Genre(rs.getInt("id"), rs.getString("name")));
                });
        return films;
    }
}
