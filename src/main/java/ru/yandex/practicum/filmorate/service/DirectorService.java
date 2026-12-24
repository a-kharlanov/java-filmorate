package ru.yandex.practicum.filmorate.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Director;
import ru.yandex.practicum.filmorate.storage.director.DirectorStorage;

import java.util.Collection;

@Slf4j
@Service
public class DirectorService {
    private final DirectorStorage directorStorage;

    public DirectorService(DirectorStorage directorStorage) {
        this.directorStorage = directorStorage;
    }

    public Collection<Director> findAll() {
        return directorStorage.findAll();
    }

    public Director getById(long id) {
        return directorStorage.findById(id)
                .orElseThrow(() -> {
                    log.warn("Режиссёр с id = {} не найден", id);
                    return new NotFoundException("Режиссёр с id = " + id + " не найден");
                });
    }

    public Director create(Director director) {
        log.info("Создание режиссёра: {}", director);
        Director created = directorStorage.create(director);
        log.info("Режиссёр создан, id = {}", created.getId());
        return created;
    }

    public Director update(Director newDirector) {
        log.info("Обновление режиссёра: {}", newDirector);
        getById(newDirector.getId());
        Director updated = directorStorage.update(newDirector);
        log.info("Режиссёр обновлён, id = {}", updated.getId());
        return updated;
    }

    public void delete(long id) {
        getById(id);
        directorStorage.delete(id);
        log.info("Режиссёр удалён, id = {}", id);
    }
}