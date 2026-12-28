package ru.macstudio.colorpicker.presentation.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import ru.macstudio.colorpicker.domain.model.ThemeCatalogModel;
import ru.macstudio.colorpicker.domain.model.ThemeModel;
import ru.macstudio.colorpicker.domain.port.ThemeRepository;
import ru.macstudio.colorpicker.domain.port.ThemeSource;
import ru.macstudio.colorpicker.presentation.theme.SceneTheme;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/**
 * Выбор и смена темы приложения: каталог из ThemeSource, хранение выбора в ThemeRepository,
 * применение UI (UiTheme/FlatLaf) и 3D (SceneTheme). Не печатает в stdout/stderr и не хранит
 * mutable static; предупреждения отдаёт через {@link #warnings()}.
 */
public final class ThemeController {
    private final ThemeSource source;
    private final ThemeRepository repository;
    private final ThemeCatalogModel catalog;
    private final List<String> warnings;
    private final List<Consumer<ThemeModel>> listeners = new ArrayList<>();
    private ThemeModel currentTheme;
    private SceneTheme currentSceneTheme;

    public ThemeController(ThemeSource source, ThemeRepository repository) {
        if (source == null) {
            throw new IllegalArgumentException("Источник тем не задан");
        }
        if (repository == null) {
            throw new IllegalArgumentException("Хранилище темы не задано");
        }
        this.source = source;
        this.repository = repository;
        this.catalog = source.loadCatalog();
        this.warnings = new ArrayList<>(catalog.warnings());
    }

    public List<ThemeModel> themes() {
        return catalog.themes();
    }

    public ThemeModel currentTheme() {
        return currentTheme;
    }

    public SceneTheme currentSceneTheme() {
        return currentSceneTheme == null ? SceneTheme.defaults() : currentSceneTheme;
    }

    public List<String> warnings() {
        return List.copyOf(warnings);
    }

    public void addListener(Consumer<ThemeModel> listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(Consumer<ThemeModel> listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    /**
     * Стартовая тема в EDT до создания окна. Приоритет: валидный явный id → сохранённый Preferences →
     * wildberries → первая валидная тема → встроенный fallback. Сохраняется только успешный явный выбор;
     * слушатели на старте не уведомляются.
     */
    public void applyStartup(String requestedId) {
        boolean explicit = requestedId != null && !requestedId.isBlank();
        if (explicit) {
            String id = requestedId.trim();
            ThemeModel requested = findTheme(id);
            if (requested == null) {
                warnings.add("Тема не найдена: " + id);
            } else if (tryApply(requested)) {
                saveQuietly(requested.id());
                return;
            }
            applyDefaultChain();
            return;
        }
        String saved = loadSavedQuietly();
        if (saved != null && !saved.isBlank()) {
            String id = saved.trim();
            ThemeModel stored = findTheme(id);
            if (stored == null) {
                warnings.add("Сохранённая тема не найдена: " + id);
            } else if (tryApply(stored)) {
                return;
            }
        }
        applyDefaultChain();
    }

    /**
     * Рантайм-переключение темы (EDT): неизвестный/битый id → false, текущая тема и Preferences
     * сохраняются; при сбое UiTheme.apply прежняя/fallback тема применяется заново и слушатели
     * уведомляются для восстановления дерева компонентов.
     */
    public boolean switchTheme(String requestedId) {
        if (requestedId == null || requestedId.isBlank()) {
            warnings.add("Не задан id темы для переключения");
            return false;
        }
        String id = requestedId.trim();
        ThemeModel model = findTheme(id);
        if (model == null) {
            warnings.add("Тема не найдена: " + id);
            return false;
        }
        SceneTheme scene;
        try {
            scene = SceneTheme.parse(model);
        } catch (RuntimeException ex) {
            warnings.add("Тема «" + id + "» не применена: " + ex.getMessage());
            return false;
        }
        ThemeModel previousTheme = currentTheme;
        try {
            UiTheme.apply(model);
        } catch (RuntimeException ex) {
            warnings.add("Тема «" + id + "» не применена: " + ex.getMessage());
            restoreUi(previousTheme);
            notifyListeners(previousTheme);
            return false;
        }
        currentTheme = model;
        currentSceneTheme = scene;
        saveQuietly(id);
        notifyListeners(model);
        return true;
    }

    /**
     * 3D-тема для --stand-poster: без Swing/UI и без Preferences. Явный id или wildberries;
     * ошибки → предупреждение и откат на валидный scene wildberries/встроенный WB.
     */
    public SceneTheme resolvePosterTheme(String requestedId) {
        String id = requestedId == null || requestedId.isBlank() ? "wildberries" : requestedId.trim();
        ThemeModel model = findTheme(id);
        if (model != null) {
            try {
                return SceneTheme.parse(model);
            } catch (RuntimeException ex) {
                warnings.add("Тема постера «" + id + "» не применена: " + ex.getMessage());
            }
        } else {
            warnings.add("Тема постера не найдена: " + id);
        }
        if (!"wildberries".equals(id)) {
            ThemeModel wb = findTheme("wildberries");
            if (wb != null) {
                try {
                    return SceneTheme.parse(wb);
                } catch (RuntimeException ex) {
                    warnings.add("Тема постера «wildberries» не применена: " + ex.getMessage());
                }
            }
        }
        return SceneTheme.defaults();
    }

    private void applyDefaultChain() {
        ThemeModel wb = findTheme("wildberries");
        if (wb != null && tryApply(wb)) {
            return;
        }
        for (ThemeModel candidate : catalog.themes()) {
            if (wb != null && candidate.id().equals(wb.id())) {
                continue;
            }
            if (tryApply(candidate)) {
                return;
            }
        }
        applyBuiltinFallback();
    }

    private boolean tryApply(ThemeModel model) {
        try {
            SceneTheme scene = SceneTheme.parse(model);
            UiTheme.apply(model);
            currentTheme = model;
            currentSceneTheme = scene;
            return true;
        } catch (RuntimeException ex) {
            warnings.add("Тема «" + model.id() + "» не применена: " + ex.getMessage());
            return false;
        }
    }

    private void applyBuiltinFallback() {
        try {
            UiTheme.applyFallback();
        } catch (RuntimeException ex) {
            warnings.add("Не удалось применить fallback-тему: " + ex.getMessage());
        }
        currentTheme = null;
        currentSceneTheme = SceneTheme.defaults();
    }

    private void restoreUi(ThemeModel previousTheme) {
        try {
            if (previousTheme != null) {
                UiTheme.apply(previousTheme);
            } else {
                UiTheme.applyFallback();
            }
        } catch (RuntimeException ex) {
            warnings.add("Откат темы не удался: " + ex.getMessage());
            try {
                UiTheme.applyFallback();
            } catch (RuntimeException fallbackEx) {
                warnings.add("Fallback-тема не применена: " + fallbackEx.getMessage());
            }
        }
    }

    private ThemeModel findTheme(String id) {
        if (id == null) {
            return null;
        }
        return catalog.find(id).orElse(null);
    }

    private String loadSavedQuietly() {
        try {
            return repository.loadThemeId().orElse(null);
        } catch (RuntimeException ex) {
            warnings.add("Не удалось прочитать сохранённую тему: " + ex.getMessage());
            return null;
        }
    }

    private void saveQuietly(String id) {
        try {
            repository.saveThemeId(id);
        } catch (RuntimeException ex) {
            warnings.add("Не удалось сохранить тему: " + ex.getMessage());
        }
    }

    private void notifyListeners(ThemeModel model) {
        for (Consumer<ThemeModel> listener : new ArrayList<>(listeners)) {
            try {
                listener.accept(model);
            } catch (RuntimeException ex) {
                warnings.add("Слушатель темы завершился ошибкой: " + ex.getMessage());
            }
        }
    }
}
