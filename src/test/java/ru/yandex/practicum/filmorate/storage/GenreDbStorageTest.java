package ru.yandex.practicum.filmorate.storage;

import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.storage.genre.GenreDbStorage;

import static org.assertj.core.api.Assertions.assertThat;

@JdbcTest
@AutoConfigureTestDatabase
@Import(GenreDbStorage.class)
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class GenreDbStorageTest {
    private final GenreDbStorage genreStorage;

    @Test
    void findAllReturnsSixGenresOrderedById() {
        assertThat(genreStorage.findAll()).extracting(Genre::getId).containsExactly(1, 2, 3, 4, 5, 6);
        assertThat(genreStorage.findAll()).extracting(Genre::getName)
                .containsExactly("Комедия", "Драма", "Мультфильм", "Триллер", "Документальный", "Боевик");
    }

    @Test
    void findByIdReturnsGenre() {
        assertThat(genreStorage.findById(1)).contains(new Genre(1, "Комедия"));
    }

    @Test
    void findByIdReturnsEmptyForUnknownId() {
        assertThat(genreStorage.findById(999)).isEmpty();
    }
}
