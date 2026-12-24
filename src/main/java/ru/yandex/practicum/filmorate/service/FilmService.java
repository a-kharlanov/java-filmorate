package ru.yandex.practicum.filmorate.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.EventType;
import ru.yandex.practicum.filmorate.model.Operation;
import ru.yandex.practicum.filmorate.storage.event.EventStorage;
import ru.yandex.practicum.filmorate.storage.director.DirectorStorage;
import ru.yandex.practicum.filmorate.storage.film.FilmStorage;
import ru.yandex.practicum.filmorate.storage.user.UserStorage;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

@Slf4j
@Service
public class FilmService {
    private final FilmStorage filmStorage;
    private final UserStorage userStorage;
    private final DirectorStorage directorStorage;
    private final EventStorage eventStorage;

    public FilmService(FilmStorage filmStorage, UserStorage userStorage,
                       DirectorStorage directorStorage, EventStorage eventStorage) {
        this.filmStorage = filmStorage;
        this.userStorage = userStorage;
        this.directorStorage = directorStorage;
        this.eventStorage = eventStorage;
    }

    public Collection<Film> findAll() {
        return filmStorage.findAll();
    }

    public Film getById(long id) {
        return filmStorage.findById(id)
                .orElseThrow(() -> {
                    log.warn("Фильм с id = {} не найден", id);
                    return new NotFoundException("Фильм с id = " + id + " не найден");
                });
    }

    public Film create(Film film) {
        log.info("Создание фильма: {}", film);
        Film created = filmStorage.create(film);
        log.info("Фильм создан, id = {}", created.getId());
        return created;
    }

    public Film update(Film newFilm) {
        log.info("Обновление фильма: {}", newFilm);
        getById(newFilm.getId());
        Film updated = filmStorage.update(newFilm);
        log.info("Фильм обновлён, id = {}", updated.getId());
        return updated;
    }

    @Transactional
    public void addLike(long filmId, long userId) {
        getById(filmId);
        checkUserExists(userId);
        filmStorage.addLike(filmId, userId);
        eventStorage.add(userId, EventType.LIKE, Operation.ADD, filmId);
        log.info("Пользователь {} поставил лайк фильму {}", userId, filmId);
    }

    @Transactional
    public void removeLike(long filmId, long userId) {
        getById(filmId);
        checkUserExists(userId);
        filmStorage.removeLike(filmId, userId);
        eventStorage.add(userId, EventType.LIKE, Operation.REMOVE, filmId);
        log.info("Пользователь {} убрал лайк у фильма {}", userId, filmId);
    }

    public Collection<Film> getPopular(int count, Integer genreId, Integer year) {
        if (count <= 0) {
            log.warn("Некорректное значение count = {}", count);
            throw new ValidationException("Параметр count должен быть положительным");
        }
        if (genreId != null && genreId <= 0) {
            log.warn("Некорректное значение genreId = {}", genreId);
            throw new ValidationException("Параметр genreId должен быть положительным");
        }
        if (year != null && year <= 0) {
            log.warn("Некорректное значение year = {}", year);
            throw new ValidationException("Параметр year должен быть положительным");
        }
        log.info("Получение популярных фильмов: count = {}, genreId = {}, year = {}",
                count, genreId, year);
        return filmStorage.findPopular(count, genreId, year);
    }

    public Collection<Film> getCommon(long userId, long friendId) {
        checkUserExists(userId);
        checkUserExists(friendId);
        log.info("Получение общих фильмов для пользователей {} и {}", userId, friendId);
        return filmStorage.findCommon(userId, friendId);
    }

    public Collection<Film> getRecommendations(long userId) {
        checkUserExists(userId);
        log.info("Получение рекомендаций для пользователя {}", userId);
        return filmStorage.findRecommendations(userId);
    }

    public Collection<Film> getFilmsByDirector(long directorId, String sortBy) {
        if (directorStorage.findById(directorId).isEmpty()) {
            log.warn("Режиссёр с id = {} не найден", directorId);
            throw new NotFoundException("Режиссёр с id = " + directorId + " не найден");
        }
        String sort = sortBy == null ? "" : sortBy.trim().toLowerCase();
        return switch (sort) {
            case "year" -> filmStorage.findByDirectorSortedByYear(directorId);
            case "likes" -> filmStorage.findByDirectorSortedByLikes(directorId);
            default -> {
                log.warn("Некорректное значение sortBy = {}", sortBy);
                throw new ValidationException("Параметр sortBy должен принимать значения year или likes");
            }
        };
    }

    public Collection<Film> search(String query, String by) {
        if (query == null || query.isBlank()) {
            log.warn("Пустой query в поиске фильмов");
            throw new ValidationException("Параметр query не должен быть пустым");
        }
        if (by == null || by.isBlank()) {
            log.warn("Пустой by в поиске фильмов");
            throw new ValidationException("Параметр by должен принимать значения title, director, description или их комбинацию");
        }
        Set<String> searchBy = new HashSet<>();
        for (String part : by.split(",")) {
            String value = part.trim().toLowerCase();
            if (value.isEmpty()) {
                continue;
            }
            if (!value.equals("title") && !value.equals("director") && !value.equals("description")) {
                log.warn("Недопустимое значение by: {}", part);
                throw new ValidationException("Недопустимое значение параметра by: " + part);
            }
            searchBy.add(value);
        }
        if (searchBy.isEmpty()) {
            throw new ValidationException("Параметр by должен содержать хотя бы одно значение");
        }
        log.info("Поиск фильмов: query = {}, by = {}", query, searchBy);
        return filmStorage.search(query, searchBy);
    }

    private void checkUserExists(long userId) {
        if (userStorage.findById(userId).isEmpty()) {
            log.warn("Пользователь с id = {} не найден", userId);
            throw new NotFoundException("Пользователь с id = " + userId + " не найден");
        }
    }

    public void delete(long filmId) {
        getById(filmId);
        filmStorage.delete(filmId);
        log.info("Фильм с id = {} удалён", filmId);
    }
}