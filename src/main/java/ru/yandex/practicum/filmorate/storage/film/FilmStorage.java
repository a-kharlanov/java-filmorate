package ru.yandex.practicum.filmorate.storage.film;

import ru.yandex.practicum.filmorate.model.Film;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;

public interface FilmStorage {
    Collection<Film> findAll();

    Optional<Film> findById(long id);

    Film create(Film film);

    Film update(Film film);

    void delete(long id);

    void addLike(long filmId, long userId);

    void removeLike(long filmId, long userId);

    Collection<Film> findPopular(int count, Integer genreId, Integer year);

    Collection<Film> findByDirectorSortedByYear(long directorId);

    Collection<Film> findByDirectorSortedByLikes(long directorId);

    Collection<Film> findCommon(long userId, long friendId);

    Collection<Film> findRecommendations(long userId);

    Collection<Film> search(String query, Set<String> by);
}