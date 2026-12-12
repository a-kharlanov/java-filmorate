package ru.yandex.practicum.filmorate.storage;

import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import ru.yandex.practicum.filmorate.model.Mpa;
import ru.yandex.practicum.filmorate.storage.mpa.MpaDbStorage;

import static org.assertj.core.api.Assertions.assertThat;

@JdbcTest
@AutoConfigureTestDatabase
@Import(MpaDbStorage.class)
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class MpaDbStorageTest {
    private final MpaDbStorage mpaStorage;

    @Test
    void findAllReturnsFiveRatingsOrderedById() {
        assertThat(mpaStorage.findAll()).extracting(Mpa::getId).containsExactly(1, 2, 3, 4, 5);
        assertThat(mpaStorage.findAll()).extracting(Mpa::getName)
                .containsExactly("G", "PG", "PG-13", "R", "NC-17");
    }

    @Test
    void findByIdReturnsRating() {
        assertThat(mpaStorage.findById(3)).contains(new Mpa(3, "PG-13"));
    }

    @Test
    void findByIdReturnsEmptyForUnknownId() {
        assertThat(mpaStorage.findById(999)).isEmpty();
    }
}
