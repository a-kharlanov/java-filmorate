package ru.yandex.practicum.filmorate.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Review {
    @EqualsAndHashCode.Include
    private long reviewId;

    @NotBlank
    @Size(max = 2000)
    private String content;

    @NotNull
    private Boolean isPositive;

    @Positive
    private long userId;

    @Positive
    private long filmId;

    private int useful;
}