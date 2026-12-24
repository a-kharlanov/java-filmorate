package ru.yandex.practicum.filmorate.storage;

import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.model.Mpa;
import ru.yandex.practicum.filmorate.model.User;
import ru.yandex.practicum.filmorate.storage.film.FilmDbStorage;
import ru.yandex.practicum.filmorate.storage.user.UserDbStorage;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@JdbcTest
@AutoConfigureTestDatabase
@Import({FilmDbStorage.class, UserDbStorage.class})
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class FilmDbStorageTest {
    private final FilmDbStorage filmStorage;
    private final UserDbStorage userStorage;
    private final JdbcTemplate jdbc;

    private Film newFilm(String name, int mpaId, int... genreIds) {
        Film film = new Film();
        film.setName(name);
        film.setDescription("Описание " + name);
        film.setReleaseDate(LocalDate.of(2000, 1, 1));
        film.setDuration(100);
        film.setMpa(new Mpa(mpaId, null));
        Set<Genre> genres = new LinkedHashSet<>();
        for (int genreId : genreIds) {
            genres.add(new Genre(genreId, null));
        }
        film.setGenres(genres);
        return filmStorage.create(film);
    }

    private User newUser(String login) {
        User user = new User();
        user.setEmail(login + "@mail.ru");
        user.setLogin(login);
        user.setName(login);
        return userStorage.create(user);
    }

    @Test
    void searchByDescriptionIgnoresCase() {
        Film film = newFilm("Фильм", 1);
        newFilm("Другой", 1);

        assertThat(filmStorage.search("ОПИСАНИЕ фильм", Set.of("description")))
                .extracting(Film::getId)
                .containsExactly(film.getId());
    }

    @Test
    void createReturnsFilmWithMpaAndGenresNames() {
        Film created = newFilm("Фильм", 3, 2, 1);

        assertThat(created.getId()).isPositive();
        assertThat(created.getMpa()).isEqualTo(new Mpa(3, "PG-13"));
        assertThat(created.getGenres()).extracting(Genre::getName).containsExactly("Комедия", "Драма");
    }

    @Test
    void findByIdReturnsSavedFields() {
        Film created = newFilm("Фильм", 1, 4);

        Film found = filmStorage.findById(created.getId()).orElseThrow();

        assertThat(found.getName()).isEqualTo("Фильм");
        assertThat(found.getDescription()).isEqualTo("Описание Фильм");
        assertThat(found.getReleaseDate()).isEqualTo(LocalDate.of(2000, 1, 1));
        assertThat(found.getDuration()).isEqualTo(100);
        assertThat(found.getMpa().getName()).isEqualTo("G");
        assertThat(found.getGenres()).extracting(Genre::getId).containsExactly(4);
    }

    @Test
    void findByIdReturnsEmptyForUnknownId() {
        assertThat(filmStorage.findById(9999)).isEmpty();
    }

    @Test
    void filmWithoutMpaAndGenresIsSaved() {
        Film film = new Film();
        film.setName("Без рейтинга");
        film.setReleaseDate(LocalDate.of(2010, 5, 5));
        film.setDuration(90);

        Film created = filmStorage.create(film);

        assertThat(created.getMpa()).isNull();
        assertThat(created.getGenres()).isEmpty();
    }

    @Test
    void findAllReturnsFilmsWithGenres() {
        Film first = newFilm("Первый", 1, 1, 2);
        Film second = newFilm("Второй", 2);

        List<Film> films = List.copyOf(filmStorage.findAll());

        assertThat(films).extracting(Film::getId).contains(first.getId(), second.getId());
        Film foundFirst = films.stream().filter(f -> f.getId() == first.getId()).findFirst().orElseThrow();
        Film foundSecond = films.stream().filter(f -> f.getId() == second.getId()).findFirst().orElseThrow();
        assertThat(foundFirst.getGenres()).hasSize(2);
        assertThat(foundSecond.getGenres()).isEmpty();
    }

    @Test
    void updateReplacesFieldsAndGenres() {
        Film film = newFilm("Старое", 1, 1, 2);
        film.setName("Новое");
        film.setDuration(120);
        film.setMpa(new Mpa(5, null));
        film.setGenres(new LinkedHashSet<>(Set.of(new Genre(6, null))));

        Film updated = filmStorage.update(film);

        assertThat(updated.getName()).isEqualTo("Новое");
        assertThat(updated.getDuration()).isEqualTo(120);
        assertThat(updated.getMpa()).isEqualTo(new Mpa(5, "NC-17"));
        assertThat(updated.getGenres()).extracting(Genre::getName).containsExactly("Боевик");
    }

    @Test
    void deleteRemovesFilm() {
        Film film = newFilm("Удаляемый", 1, 1);

        filmStorage.delete(film.getId());

        assertThat(filmStorage.findById(film.getId())).isEmpty();
    }

    @Test
    void popularReturnsFilmsOrderedByLikesAndLimitedByCount() {
        Film none = newFilm("Без лайков", 1);
        Film one = newFilm("Один лайк", 1);
        Film two = newFilm("Два лайка", 1);
        User u1 = newUser("u1");
        User u2 = newUser("u2");
        filmStorage.addLike(one.getId(), u1.getId());
        filmStorage.addLike(two.getId(), u1.getId());
        filmStorage.addLike(two.getId(), u2.getId());

        assertThat(filmStorage.findPopular(3, null, null)).extracting(Film::getId)
                .startsWith(two.getId(), one.getId())
                .contains(none.getId());
        assertThat(filmStorage.findPopular(1, null, null)).extracting(Film::getId).containsExactly(two.getId());
    }

    private Film newFilmOfYear(String name, int year, int... genreIds) {
        Film film = new Film();
        film.setName(name);
        film.setDescription("Описание " + name);
        film.setReleaseDate(LocalDate.of(year, 6, 1));
        film.setDuration(100);
        film.setMpa(new Mpa(1, null));
        Set<Genre> genres = new LinkedHashSet<>();
        for (int genreId : genreIds) {
            genres.add(new Genre(genreId, null));
        }
        film.setGenres(genres);
        return filmStorage.create(film);
    }

    private void likeBy(Film film, User... users) {
        for (User user : users) {
            filmStorage.addLike(film.getId(), user.getId());
        }
    }

    @Test
    void popularFilteredByGenreReturnsOnlyFilmsOfThatGenre() {
        Film comedyTop = newFilmOfYear("Комедия 1", 2000, 1);
        Film dramaTop = newFilmOfYear("Драма", 2000, 2);
        Film comedyLow = newFilmOfYear("Комедия 2", 2000, 1, 2);
        User u1 = newUser("u1");
        User u2 = newUser("u2");
        User u3 = newUser("u3");
        likeBy(comedyTop, u1, u2);
        likeBy(dramaTop, u1, u2, u3);
        likeBy(comedyLow, u1);

        assertThat(filmStorage.findPopular(10, 1, null)).extracting(Film::getId)
                .containsExactly(comedyTop.getId(), comedyLow.getId());
        assertThat(filmStorage.findPopular(10, 2, null)).extracting(Film::getId)
                .containsExactly(dramaTop.getId(), comedyLow.getId());
    }

    @Test
    void popularFilteredByYearReturnsOnlyFilmsOfThatYear() {
        Film old = newFilmOfYear("Старый", 1999);
        Film newTop = newFilmOfYear("Новый 1", 2005);
        Film newLow = newFilmOfYear("Новый 2", 2005);
        User u1 = newUser("u1");
        User u2 = newUser("u2");
        likeBy(old, u1, u2);
        likeBy(newTop, u1, u2);
        likeBy(newLow, u1);

        assertThat(filmStorage.findPopular(10, null, 2005)).extracting(Film::getId)
                .containsExactly(newTop.getId(), newLow.getId());
    }

    @Test
    void popularFilteredByGenreAndYearAppliesBothFilters() {
        Film match = newFilmOfYear("Подходит", 2010, 1);
        Film wrongYear = newFilmOfYear("Другой год", 2011, 1);
        Film wrongGenre = newFilmOfYear("Другой жанр", 2010, 2);
        User u1 = newUser("u1");
        User u2 = newUser("u2");
        likeBy(match, u1);
        likeBy(wrongYear, u1, u2);
        likeBy(wrongGenre, u1, u2);

        assertThat(filmStorage.findPopular(10, 1, 2010)).extracting(Film::getId)
                .containsExactly(match.getId());
    }

    @Test
    void popularWithFiltersRespectsCount() {
        Film first = newFilmOfYear("Первый", 2012, 3);
        Film second = newFilmOfYear("Второй", 2012, 3);
        Film third = newFilmOfYear("Третий", 2012, 3);
        User u1 = newUser("u1");
        User u2 = newUser("u2");
        User u3 = newUser("u3");
        likeBy(first, u1, u2, u3);
        likeBy(second, u1, u2);
        likeBy(third, u1);

        assertThat(filmStorage.findPopular(2, 3, 2012)).extracting(Film::getId)
                .containsExactly(first.getId(), second.getId());
    }

    @Test
    void popularWithFiltersReturnsEmptyWhenNothingMatches() {
        newFilmOfYear("Фильм", 2000, 1);

        assertThat(filmStorage.findPopular(10, 6, null)).isEmpty();
        assertThat(filmStorage.findPopular(10, null, 1850)).isEmpty();
        assertThat(filmStorage.findPopular(10, 1, 2020)).isEmpty();
    }

    @Test
    void popularFilteredFilmsKeepAllTheirGenres() {
        Film film = newFilmOfYear("Два жанра", 2000, 1, 2);
        likeBy(film, newUser("u1"));

        Film found = filmStorage.findPopular(10, 1, 2000).iterator().next();

        assertThat(found.getGenres()).extracting(Genre::getId).containsExactly(1, 2);
    }

    @Test
    void addLikeTwiceCountsOnce() {
        Film film = newFilm("Фильм", 1);
        Film other = newFilm("Другой", 1);
        User user = newUser("u");
        User second = newUser("u2");
        filmStorage.addLike(film.getId(), user.getId());
        filmStorage.addLike(film.getId(), user.getId());
        filmStorage.addLike(other.getId(), user.getId());
        filmStorage.addLike(other.getId(), second.getId());

        assertThat(filmStorage.findPopular(2, null, null)).extracting(Film::getId)
                .containsExactly(other.getId(), film.getId());
    }

    @Test
    void removeLikeLowersPopularity() {
        Film a = newFilm("A", 1);
        Film b = newFilm("B", 1);
        User u1 = newUser("u1");
        User u2 = newUser("u2");
        filmStorage.addLike(a.getId(), u1.getId());
        filmStorage.addLike(a.getId(), u2.getId());
        filmStorage.addLike(b.getId(), u1.getId());

        filmStorage.removeLike(a.getId(), u1.getId());
        filmStorage.removeLike(a.getId(), u2.getId());

        assertThat(filmStorage.findPopular(2, null, null)).extracting(Film::getId)
                .containsExactly(b.getId(), a.getId());
    }

    @Test
    void createWithUnknownMpaThrowsNotFound() {
        assertThatThrownBy(() -> newFilm("Фильм", 999))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void createWithUnknownGenreThrowsNotFound() {
        assertThatThrownBy(() -> newFilm("Фильм", 1, 1, 999))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void updateWithUnknownGenreThrowsNotFoundAndKeepsOldGenres() {
        Film film = newFilm("Фильм", 1, 1);
        film.setGenres(new LinkedHashSet<>(Set.of(new Genre(999, null))));

        assertThatThrownBy(() -> filmStorage.update(film)).isInstanceOf(NotFoundException.class);

        assertThat(filmStorage.findById(film.getId()).orElseThrow().getGenres())
                .extracting(Genre::getId).containsExactly(1);
    }

    @Test
    void findCommonReturnsSharedFilmsSortedByTotalLikesDesc() {
        Film lessPopularCommon = newFilm("Общий с 2 лайками", 1);
        Film morePopularCommon = newFilm("Общий с 3 лайками", 1);
        Film onlyUser1 = newFilm("Только у первого", 1);
        Film onlyUser2 = newFilm("Только у второго", 1);

        User u1 = newUser("common_u1");
        User u2 = newUser("common_u2");
        User u3 = newUser("common_u3");

        // Оба лайкнули morePopularCommon и lessPopularCommon
        filmStorage.addLike(morePopularCommon.getId(), u1.getId());
        filmStorage.addLike(morePopularCommon.getId(), u2.getId());
        filmStorage.addLike(morePopularCommon.getId(), u3.getId()); // всего 3 лайка

        filmStorage.addLike(lessPopularCommon.getId(), u1.getId());
        filmStorage.addLike(lessPopularCommon.getId(), u2.getId()); // всего 2 лайка

        // Фильмы только одного из пользователей в общие попадать не должны
        filmStorage.addLike(onlyUser1.getId(), u1.getId());
        filmStorage.addLike(onlyUser2.getId(), u2.getId());

        assertThat(filmStorage.findCommon(u1.getId(), u2.getId()))
                .extracting(Film::getId)
                .containsExactly(morePopularCommon.getId(), lessPopularCommon.getId());
    }

    @Test
    void findCommonReturnsEmptyListWhenNoSharedFilms() {
        Film f1 = newFilm("Фильм 1", 1);
        Film f2 = newFilm("Фильм 2", 1);
        User u1 = newUser("no_common_1");
        User u2 = newUser("no_common_2");

        filmStorage.addLike(f1.getId(), u1.getId());
        filmStorage.addLike(f2.getId(), u2.getId());

        assertThat(filmStorage.findCommon(u1.getId(), u2.getId())).isEmpty();
    }

    @Test
    void findRecommendationsReturnsFilmsOfMostSimilarUser() {
        Film a = newFilm("A", 1);
        Film b = newFilm("B", 1);
        Film c = newFilm("C", 1);
        Film d = newFilm("D", 1);
        User me = newUser("me");
        User similar = newUser("similar");
        User other = newUser("other");

        filmStorage.addLike(a.getId(), me.getId());
        filmStorage.addLike(b.getId(), me.getId());
        filmStorage.addLike(a.getId(), similar.getId());
        filmStorage.addLike(b.getId(), similar.getId());
        filmStorage.addLike(c.getId(), similar.getId());
        filmStorage.addLike(a.getId(), other.getId());
        filmStorage.addLike(d.getId(), other.getId());

        assertThat(filmStorage.findRecommendations(me.getId()))
                .extracting(Film::getId)
                .containsExactly(c.getId());
    }

    @Test
    void findRecommendationsIsEmptyWhenNoCommonLikes() {
        Film a = newFilm("A", 1);
        Film b = newFilm("B", 1);
        User me = newUser("me");
        User stranger = newUser("stranger");

        filmStorage.addLike(a.getId(), me.getId());
        filmStorage.addLike(b.getId(), stranger.getId());

        assertThat(filmStorage.findRecommendations(me.getId())).isEmpty();
    }

    @Test
    void findRecommendationsIsEmptyWhenUserHasNoLikes() {
        Film a = newFilm("A", 1);
        User me = newUser("me");
        User other = newUser("other");

        filmStorage.addLike(a.getId(), other.getId());

        assertThat(filmStorage.findRecommendations(me.getId())).isEmpty();
    }

    @Test
    void findRecommendationsIsEmptyWhenSimilarUserHasNothingNew() {
        Film a = newFilm("A", 1);
        User me = newUser("me");
        User other = newUser("other");

        filmStorage.addLike(a.getId(), me.getId());
        filmStorage.addLike(a.getId(), other.getId());

        assertThat(filmStorage.findRecommendations(me.getId())).isEmpty();
    }

    @Test
    void deleteCascadesGenresAndLikes() {
        Film film = newFilm("Каскад", 1, 1, 2);
        User user = newUser("liker");
        filmStorage.addLike(film.getId(), user.getId());

        filmStorage.delete(film.getId());

        assertThat(filmStorage.findById(film.getId())).isEmpty();
        Integer genresCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM film_genres WHERE film_id = ?", Integer.class, film.getId());
        Integer likesCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM film_likes WHERE film_id = ?", Integer.class, film.getId());
        assertThat(genresCount).isZero();
        assertThat(likesCount).isZero();
    }
}
