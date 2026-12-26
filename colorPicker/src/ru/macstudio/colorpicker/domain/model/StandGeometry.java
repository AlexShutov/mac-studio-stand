package ru.macstudio.colorpicker.domain.model;

/**
 * Неизменяемая геометрия подставки: единый меш с атрибутом id части у каждой вершины.
 * Координаты — миллиметры, ось Y направлена вверх (те же координаты, что в сцене видео-рендера проекта).
 * id: 1 — корпус; 2..45 — окна углов (окно N = id 1+N); 46..49 — знаки ∞, ∯, ∇², ∂; 0 — фон.
 */
public final class StandGeometry {
    public static final int ID_COUNT = 50;
    public static final int ID_BODY = 1;
    public static final int ID_WINDOW_FIRST = 2;
    public static final int ID_WINDOW_LAST = 45;
    public static final int ID_SIGN_FIRST = 46;
    public static final int ID_SIGN_LAST = 49;

    public final float[] positions;
    public final float[] normals;
    public final int[] ids;
    public final int[] indices;
    public final float[] boundsMin;
    public final float[] boundsMax;
    public final Part[] parts;

    /** Часть ассета: имя, id и диапазоны в общих буферах. */
    public record Part(String name, int id, int vertexOffset, int vertexCount, int indexOffset, int indexCount) {
    }

    public StandGeometry(float[] positions, float[] normals, int[] ids, int[] indices,
                         float[] boundsMin, float[] boundsMax, Part[] parts) {
        if (positions == null || normals == null || ids == null || indices == null) {
            throw new IllegalArgumentException("Буферы геометрии не заданы");
        }
        if (positions.length != ids.length * 3 || normals.length != ids.length * 3) {
            throw new IllegalArgumentException("Размеры буферов геометрии не согласованы");
        }
        if (boundsMin == null || boundsMax == null || boundsMin.length != 3 || boundsMax.length != 3) {
            throw new IllegalArgumentException("Габарит геометрии не задан");
        }
        for (int index : indices) {
            if (index < 0 || index >= ids.length) {
                throw new IllegalArgumentException("Индекс вершины вне буфера: " + index);
            }
        }
        this.positions = positions;
        this.normals = normals;
        this.ids = ids;
        this.indices = indices;
        this.boundsMin = boundsMin.clone();
        this.boundsMax = boundsMax.clone();
        this.parts = parts == null ? new Part[0] : parts.clone();
    }

    public static int signId(MainColorRole role) {
        if (role == null) {
            return 0;
        }
        return switch (role) {
            case INFINITY -> ID_SIGN_FIRST;
            case CLOSED_DOUBLE_INTEGRAL -> ID_SIGN_FIRST + 1;
            case LAPLACIAN -> ID_SIGN_FIRST + 2;
            case PARTIAL_DERIVATIVE -> ID_SIGN_FIRST + 3;
            default -> 0;
        };
    }

    public static MainColorRole signRole(int id) {
        return switch (id) {
            case ID_SIGN_FIRST -> MainColorRole.INFINITY;
            case ID_SIGN_FIRST + 1 -> MainColorRole.CLOSED_DOUBLE_INTEGRAL;
            case ID_SIGN_FIRST + 2 -> MainColorRole.LAPLACIAN;
            case ID_SIGN_FIRST + 3 -> MainColorRole.PARTIAL_DERIVATIVE;
            default -> null;
        };
    }

    /** true, если в ассете есть часть с таким id. */
    public boolean hasPartId(int id) {
        for (Part part : parts) {
            if (part.id() == id) {
                return true;
            }
        }
        return false;
    }
}
