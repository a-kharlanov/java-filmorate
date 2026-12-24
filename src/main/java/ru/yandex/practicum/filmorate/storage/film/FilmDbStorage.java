package ru.yandex.practicum.filmorate.storage.film;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Director;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.model.Mpa;

import java.sql.Date;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Repository
public class FilmDbStorage implements FilmStorage {
    private static final String SELECT_FILMS =
            "SELECT f.id, f.name, f.description, f.release_date, f.duration, f.mpa_id, m.name AS mpa_name "
                    + "FROM films f LEFT JOIN mpa_ratings m ON m.id = f.mpa_id";

    private static final String GROUP_BY_FILM =
            " GROUP BY f.id, f.name, f.description, f.release_date, f.duration, f.mpa_id, m.name";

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
        return withDetails(films);
    }

    @Override
    public Optional<Film> findById(long id) {
        List<Film> films = jdbc.query(SELECT_FILMS + " WHERE f.id = ?", MAPPER, id);
        return withDetails(films).stream().findFirst();
    }

    @Override
    @Transactional
    public Film create(Film film) {
        checkReferencesExist(film);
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
        saveDirectors(id, film.getDirectors());
        return findById(id).orElseThrow();
    }

    @Override
    @Transactional
    public Film update(Film film) {
        checkReferencesExist(film);
        jdbc.update("UPDATE films SET name = ?, description = ?, release_date = ?, duration = ?, mpa_id = ? "
                        + "WHERE id = ?",
                film.getName(), film.getDescription(), Date.valueOf(film.getReleaseDate()), film.getDuration(),
                film.getMpa() == null ? null : film.getMpa().getId(), film.getId());
        jdbc.update("DELETE FROM film_genres WHERE film_id = ?", film.getId());
        saveGenres(film.getId(), film.getGenres());
        jdbc.update("DELETE FROM film_directors WHERE film_id = ?", film.getId());
        saveDirectors(film.getId(), film.getDirectors());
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
    public Collection<Film> findPopular(int count, Integer genreId, Integer year) {
        List<String> conditions = new ArrayList<>();
        List<Object> params = new ArrayList<>();

        if (genreId != null) {
            conditions.add("EXISTS (SELECT 1 FROM film_genres fg WHERE fg.film_id = f.id AND fg.genre_id = ?)");
            params.add(genreId);
        }
        if (year != null) {
            conditions.add("EXTRACT(YEAR FROM f.release_date) = ?");
            params.add(year);
        }

        String sql = SELECT_FILMS
                + " LEFT JOIN film_likes l ON l.film_id = f.id"
                + (conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions))
                + GROUP_BY_FILM
                + " ORDER BY COUNT(l.user_id) DESC, f.id"
                + " LIMIT ?";
        params.add(count);

        List<Film> films = jdbc.query(sql, MAPPER, params.toArray());
        return withDetails(films);
    }

    @Override
    public Collection<Film> findByDirectorSortedByYear(long directorId) {
        List<Film> films = jdbc.query(SELECT_FILMS
                + " JOIN film_directors fd ON fd.film_id = f.id AND fd.director_id = ?"
                + " ORDER BY f.release_date, f.id", MAPPER, directorId);
        return withDetails(films);
    }

    @Override
    public Collection<Film> findByDirectorSortedByLikes(long directorId) {
        List<Film> films = jdbc.query(SELECT_FILMS
                + " JOIN film_directors fd ON fd.film_id = f.id AND fd.director_id = ?"
                + " LEFT JOIN film_likes l ON l.film_id = f.id"
                + GROUP_BY_FILM
                + " ORDER BY COUNT(l.user_id) DESC, f.id", MAPPER, directorId);
        return withDetails(films);
    }

    @Override
    public Collection<Film> search(String query, Set<String> by) {
        String pattern = "%" + query.toLowerCase() + "%";
        List<String> conditions = new ArrayList<>();
        List<Object> params = new ArrayList<>();

        if (by.contains("title")) {
            conditions.add("LOWER(f.name) LIKE ?");
            params.add(pattern);
        }
        if (by.contains("description")) {
            conditions.add("LOWER(f.description) LIKE ?");
            params.add(pattern);
        }
        if (by.contains("director")) {
            conditions.add("EXISTS (SELECT 1 FROM film_directors fd "
                    + "JOIN directors d ON d.id = fd.director_id "
                    + "WHERE fd.film_id = f.id AND LOWER(d.name) LIKE ?)");
            params.add(pattern);
        }

        String sql = SELECT_FILMS
                + " LEFT JOIN film_likes l ON l.film_id = f.id"
                + " WHERE " + String.join(" OR ", conditions)
                + GROUP_BY_FILM
                + " ORDER BY COUNT(l.user_id) DESC, f.id";

        List<Film> films = jdbc.query(sql, MAPPER, params.toArray());
        return withDetails(films);
    }

    private void checkReferencesExist(Film film) {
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
        if (film.getDirectors() != null && !film.getDirectors().isEmpty()) {
            Set<Long> ids = film.getDirectors().stream().map(Director::getId).collect(Collectors.toSet());
            Integer count = namedJdbc.queryForObject("SELECT COUNT(*) FROM directors WHERE id IN (:ids)",
                    new MapSqlParameterSource("ids", ids), Integer.class);
            if (count == null || count != ids.size()) {
                throw new NotFoundException("Один или несколько режиссёров не найдены: " + ids);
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

    private void saveDirectors(long filmId, Collection<Director> directors) {
        if (directors == null || directors.isEmpty()) {
            return;
        }
        jdbc.batchUpdate("INSERT INTO film_directors (film_id, director_id) VALUES (?, ?)",
                directors.stream()
                        .map(director -> new Object[]{filmId, director.getId()})
                        .toList());
    }

    private List<Film> withDetails(List<Film> films) {
        if (films.isEmpty()) {
            return films;
        }
        Map<Long, Film> byId = films.stream()
                .collect(Collectors.toMap(Film::getId, Function.identity()));
        MapSqlParameterSource ids = new MapSqlParameterSource("ids", byId.keySet());
        namedJdbc.query("SELECT fg.film_id, g.id, g.name FROM film_genres fg "
                        + "JOIN genres g ON g.id = fg.genre_id "
                        + "WHERE fg.film_id IN (:ids) ORDER BY g.id",
                ids,
                rs -> {
                    byId.get(rs.getLong("film_id"))
                            .getGenres()
                            .add(new Genre(rs.getInt("id"), rs.getString("name")));
                });
        namedJdbc.query("SELECT fd.film_id, d.id, d.name FROM film_directors fd "
                        + "JOIN directors d ON d.id = fd.director_id "
                        + "WHERE fd.film_id IN (:ids) ORDER BY d.id",
                ids,
                rs -> {
                    byId.get(rs.getLong("film_id"))
                            .getDirectors()
                            .add(new Director(rs.getLong("id"), rs.getString("name")));
                });
        return films;
    }

    @Override
    public Collection<Film> findCommon(long userId, long friendId) {
        String sql = SELECT_FILMS
                + " JOIN film_likes l1 ON l1.film_id = f.id AND l1.user_id = ?"
                + " JOIN film_likes l2 ON l2.film_id = f.id AND l2.user_id = ?"
                + " LEFT JOIN film_likes all_likes ON all_likes.film_id = f.id"
                + GROUP_BY_FILM
                + " ORDER BY COUNT(all_likes.user_id) DESC, f.id";
        List<Film> films = jdbc.query(sql, MAPPER, userId, friendId);
        return withDetails(films);
    }

    @Override
    public Collection<Film> findRecommendations(long userId) {
        // twin: пользователь с максимальным числом общих лайков (при равенстве берём с меньшим id).
        // Берём фильмы, которые лайкнул он (rec), и отсекаем уже лайкнутые самим пользователем (mine).
        // Если общих лайков нет ни с кем, twin пуст, и результат тоже будет пустым.
        String sql = SELECT_FILMS
                + " JOIN film_likes rec ON rec.film_id = f.id"
                + " JOIN (SELECT l2.user_id FROM film_likes l1"
                + "       JOIN film_likes l2 ON l2.film_id = l1.film_id AND l2.user_id <> l1.user_id"
                + "       WHERE l1.user_id = ?"
                + "       GROUP BY l2.user_id"
                + "       ORDER BY COUNT(*) DESC, l2.user_id"
                + "       LIMIT 1) twin ON twin.user_id = rec.user_id"
                + " LEFT JOIN film_likes mine ON mine.film_id = f.id AND mine.user_id = ?"
                + " WHERE mine.user_id IS NULL"
                + " ORDER BY f.id";
        List<Film> films = jdbc.query(sql, MAPPER, userId, userId);
        return withDetails(films);
    }
}
