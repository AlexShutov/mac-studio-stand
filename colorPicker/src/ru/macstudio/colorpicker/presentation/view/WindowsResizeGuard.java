package ru.macstudio.colorpicker.presentation.view;

import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Window;
import java.util.Locale;

import com.sun.jna.CallbackReference;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.StdCallLibrary.StdCallCallback;
import com.sun.jna.win32.W32APIOptions;

/**
 * Подписка на системные сообщения изменения размера окна Windows: WM_GETMINMAXINFO, WM_SIZING,
 * WM_WINDOWPOSCHANGING, WM_DPICHANGED и WM_EXITSIZEMOVE. Ограничивает размер окна логическим
 * минимумом контента в физических пикселях монитора (JDK передаёт setMinimumSize в нативный
 * peer без масштаба HiDPI); окно не может быть перетащено меньше минимума и не требует таймера.
 */
public final class WindowsResizeGuard {

    private static final int GWLP_WNDPROC = -4;
    private static final int WM_GETMINMAXINFO = 0x0024;
    private static final int WM_WINDOWPOSCHANGING = 0x0046;
    private static final int WM_NCDESTROY = 0x0082;
    private static final int WM_SIZING = 0x0214;
    private static final int WM_EXITSIZEMOVE = 0x0232;
    private static final int WM_DPICHANGED = 0x02E0;

    private static final int SWP_NOSIZE = 0x0001;
    private static final int SWP_NOMOVE = 0x0002;
    private static final int SWP_NOZORDER = 0x0004;
    private static final int SWP_NOACTIVATE = 0x0010;

    private static final int WMSZ_LEFT = 1;
    private static final int WMSZ_RIGHT = 2;
    private static final int WMSZ_TOP = 3;
    private static final int WMSZ_TOPLEFT = 4;
    private static final int WMSZ_TOPRIGHT = 5;
    private static final int WMSZ_BOTTOM = 6;
    private static final int WMSZ_BOTTOMLEFT = 7;
    private static final int WMSZ_BOTTOMRIGHT = 8;

    private static final int MINMAXINFO_MIN_TRACK_X = 24;
    private static final int MINMAXINFO_MIN_TRACK_Y = 28;
    private static final int MINMAXINFO_MAX_TRACK_X = 32;
    private static final int MINMAXINFO_MAX_TRACK_Y = 36;

    private volatile int logicalMinWidth;
    private volatile int logicalMinHeight;
    private Pointer hwnd;
    private long previousProc;
    private User32.WndProc callback;
    private boolean attached;
    private boolean syncing;

    /** Подписать окно (после появления его HWND) на системные сообщения ресайза. */
    public void attach(Window window) {
        if (!isWindows() || window == null || attached) {
            return;
        }
        Pointer found = findWindow(window);
        if (found == null) {
            return;
        }
        long proc = User32.API.GetWindowLongPtrW(found, GWLP_WNDPROC);
        if (proc == 0L) {
            return;
        }
        User32.WndProc procCallback = new WndProcImpl();
        Pointer callbackPointer = CallbackReference.getFunctionPointer(procCallback);
        long installed = User32.API.SetWindowLongPtrW(found, GWLP_WNDPROC, Pointer.nativeValue(callbackPointer));
        if (installed == 0L) {
            return;
        }
        hwnd = found;
        previousProc = proc;
        callback = procCallback;
        attached = true;
    }

    /** Логический минимум окна (включая декорации); читается из системных сообщений без Swing. */
    public void setLogicalMinimum(int width, int height) {
        logicalMinWidth = Math.max(1, width);
        logicalMinHeight = Math.max(1, height);
    }

    /** Отписаться при закрытии окна, если нативное окно ещё существует. */
    public void detach() {
        if (attached && hwnd != null && previousProc != 0L) {
            User32.API.SetWindowLongPtrW(hwnd, GWLP_WNDPROC, previousProc);
        }
        attached = false;
        hwnd = null;
        previousProc = 0L;
        callback = null;
    }

    /** Физический минимум окна на мониторе с данным DPI (96 = 100%, 144 = 150%). */
    public static Dimension physicalMinimum(int logicalWidth, int logicalHeight, int dpi) {
        int effectiveDpi = dpi <= 0 ? 96 : dpi;
        return new Dimension(scaleUp(logicalWidth, effectiveDpi), scaleUp(logicalHeight, effectiveDpi));
    }

    /** Прижать прямоугольник WM_SIZING к минимуму, сохраняя неподвижный край перетаскивания. */
    public static void clampResizeRect(int[] rect, int edge, int minWidth, int minHeight) {
        if (rect == null || rect.length < 4) {
            return;
        }
        int left = rect[0];
        int top = rect[1];
        int right = rect[2];
        int bottom = rect[3];
        int widthMin = Math.max(1, minWidth);
        int heightMin = Math.max(1, minHeight);
        int width = right - left;
        if (width < widthMin) {
            int delta = widthMin - width;
            if (edge == WMSZ_LEFT || edge == WMSZ_TOPLEFT || edge == WMSZ_BOTTOMLEFT) {
                left -= delta;
            } else {
                right += delta;
            }
        }
        int height = bottom - top;
        if (height < heightMin) {
            int delta = heightMin - height;
            if (edge == WMSZ_TOP || edge == WMSZ_TOPLEFT || edge == WMSZ_TOPRIGHT) {
                top -= delta;
            } else {
                bottom += delta;
            }
        }
        rect[0] = left;
        rect[1] = top;
        rect[2] = right;
        rect[3] = bottom;
    }

    private static int dpiOf(Pointer windowHandle) {
        int dpi = windowHandle == null ? 0 : User32.API.GetDpiForWindow(windowHandle);
        return dpi > 0 ? dpi : 96;
    }

    private static int scaleUp(int logical, int dpi) {
        int value = Math.max(1, logical);
        return Math.max(1, (int) Math.ceil(value * dpi / 96.0 - 1e-9));
    }

    private Pointer findWindow(Window window) {
        int pid = (int) ProcessHandle.current().pid();
        String title = titleOf(window);
        Pointer[] found = new Pointer[1];
        User32.EnumWindowsProc enumerator = (windowHandle, ignored) -> {
            IntByReference ownerPid = new IntByReference();
            User32.API.GetWindowThreadProcessId(windowHandle, ownerPid);
            if (ownerPid.getValue() != pid) {
                return true;
            }
            char[] className = new char[64];
            int classLength = User32.API.GetClassNameW(windowHandle, className, className.length);
            if (classLength <= 0) {
                return true;
            }
            String cls = new String(className, 0, classLength);
            if (!cls.equals("SunAwtFrame") && !cls.equals("SunAwtDialog")) {
                return true;
            }
            char[] windowTitle = new char[512];
            int titleLength = User32.API.GetWindowTextW(windowHandle, windowTitle, windowTitle.length);
            if (titleLength <= 0) {
                return true;
            }
            String actualTitle = new String(windowTitle, 0, titleLength);
            if (title != null && title.equals(actualTitle)) {
                found[0] = windowHandle;
                return false;
            }
            return true;
        };
        User32.API.EnumWindows(enumerator, null);
        return found[0];
    }

    private static String titleOf(Window window) {
        if (window instanceof Frame frame) {
            return frame.getTitle();
        }
        if (window instanceof Dialog dialog) {
            return dialog.getTitle();
        }
        return window.getName();
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    private final class WndProcImpl implements User32.WndProc {
        @Override
        public long callback(Pointer windowHandle, int message, Pointer wParam, Pointer lParam) {
            long previous = previousProc;
            if (message == WM_NCDESTROY) {
                if (windowHandle != null && previous != 0L) {
                    User32.API.SetWindowLongPtrW(windowHandle, GWLP_WNDPROC, previous);
                }
                attached = false;
                hwnd = null;
                return User32.API.CallWindowProcW(previous, windowHandle, message, wParam, lParam);
            }
            long result = User32.API.CallWindowProcW(previous, windowHandle, message, wParam, lParam);
            if (!attached || windowHandle == null || lParam == null) {
                return result;
            }
            try {
                handleMessage(windowHandle, message, wParam, lParam);
            } catch (RuntimeException ignored) {
                // Нативный WndProc не должен бросать исключения в систему.
            }
            return result;
        }
    }

    private void handleMessage(Pointer windowHandle, int message, Pointer wParam, Pointer lParam) {
        switch (message) {
            case WM_GETMINMAXINFO:
                clampMinMaxInfo(windowHandle, lParam);
                break;
            case WM_SIZING:
                clampSizing(windowHandle, (int) pointerValue(wParam), lParam);
                break;
            case WM_WINDOWPOSCHANGING:
                clampWindowPos(windowHandle, lParam);
                break;
            case WM_EXITSIZEMOVE:
                ensureWindowSize(windowHandle);
                break;
            case WM_DPICHANGED:
                clampDpiRect(windowHandle, (int) pointerValue(wParam), lParam);
                break;
            default:
                break;
        }
    }

    private void clampMinMaxInfo(Pointer windowHandle, Pointer info) {
        Dimension minimum = physicalMinimum(logicalMinWidth, logicalMinHeight, dpiOf(windowHandle));
        int minX = info.getInt(MINMAXINFO_MIN_TRACK_X);
        int minY = info.getInt(MINMAXINFO_MIN_TRACK_Y);
        if (minX < minimum.width) {
            info.setInt(MINMAXINFO_MIN_TRACK_X, minimum.width);
        }
        if (minY < minimum.height) {
            info.setInt(MINMAXINFO_MIN_TRACK_Y, minimum.height);
        }
        int maxX = info.getInt(MINMAXINFO_MAX_TRACK_X);
        int maxY = info.getInt(MINMAXINFO_MAX_TRACK_Y);
        if (maxX > 0 && maxX < minimum.width) {
            info.setInt(MINMAXINFO_MAX_TRACK_X, minimum.width);
        }
        if (maxY > 0 && maxY < minimum.height) {
            info.setInt(MINMAXINFO_MAX_TRACK_Y, minimum.height);
        }
    }

    private void clampSizing(Pointer windowHandle, int edge, Pointer rectPointer) {
        int[] rect = {rectPointer.getInt(0), rectPointer.getInt(4), rectPointer.getInt(8), rectPointer.getInt(12)};
        Dimension minimum = physicalMinimum(logicalMinWidth, logicalMinHeight, dpiOf(windowHandle));
        clampResizeRect(rect, edge, minimum.width, minimum.height);
        rectPointer.setInt(0, rect[0]);
        rectPointer.setInt(4, rect[1]);
        rectPointer.setInt(8, rect[2]);
        rectPointer.setInt(12, rect[3]);
    }

    private void clampWindowPos(Pointer windowHandle, Pointer windowPos) {
        if (syncing) {
            return;
        }
        int pointerSize = Native.POINTER_SIZE;
        int flags = windowPos.getInt(2 * pointerSize + 16);
        if ((flags & SWP_NOSIZE) != 0 || User32.API.IsIconic(windowHandle) || User32.API.IsZoomed(windowHandle)) {
            return;
        }
        int widthOffset = 2 * pointerSize + 8;
        int heightOffset = 2 * pointerSize + 12;
        int width = windowPos.getInt(widthOffset);
        int height = windowPos.getInt(heightOffset);
        if (width <= 0 || height <= 0) {
            return;
        }
        Dimension minimum = physicalMinimum(logicalMinWidth, logicalMinHeight, dpiOf(windowHandle));
        if (width < minimum.width) {
            windowPos.setInt(widthOffset, minimum.width);
        }
        if (height < minimum.height) {
            windowPos.setInt(heightOffset, minimum.height);
        }
    }

    private void ensureWindowSize(Pointer windowHandle) {
        if (User32.API.IsIconic(windowHandle) || User32.API.IsZoomed(windowHandle)) {
            return;
        }
        Memory rect = new Memory(16);
        if (!User32.API.GetWindowRect(windowHandle, rect)) {
            return;
        }
        int left = rect.getInt(0);
        int top = rect.getInt(4);
        int width = rect.getInt(8) - left;
        int height = rect.getInt(12) - top;
        Dimension minimum = physicalMinimum(logicalMinWidth, logicalMinHeight, dpiOf(windowHandle));
        if (width >= minimum.width && height >= minimum.height) {
            return;
        }
        syncing = true;
        try {
            User32.API.SetWindowPos(windowHandle, Pointer.NULL, left, top,
                    Math.max(width, minimum.width), Math.max(height, minimum.height),
                    SWP_NOMOVE | SWP_NOZORDER | SWP_NOACTIVATE);
        } finally {
            syncing = false;
        }
    }

    private void clampDpiRect(Pointer windowHandle, int wParamValue, Pointer rectPointer) {
        int newDpi = (wParamValue >>> 16) & 0xFFFF;
        Dimension minimum = physicalMinimum(logicalMinWidth, logicalMinHeight, newDpi > 0 ? newDpi : dpiOf(windowHandle));
        int left = rectPointer.getInt(0);
        int top = rectPointer.getInt(4);
        int right = rectPointer.getInt(8);
        int bottom = rectPointer.getInt(12);
        if (right - left < minimum.width) {
            right = left + minimum.width;
        }
        if (bottom - top < minimum.height) {
            bottom = top + minimum.height;
        }
        rectPointer.setInt(8, right);
        rectPointer.setInt(12, bottom);
    }

    private static long pointerValue(Pointer pointer) {
        return pointer == null ? 0L : Pointer.nativeValue(pointer);
    }

    private interface User32 extends StdCallLibrary {
        User32 API = Native.load("user32", User32.class, W32APIOptions.DEFAULT_OPTIONS);

        interface EnumWindowsProc extends StdCallCallback {
            boolean callback(Pointer hwnd, Pointer lParam);
        }

        interface WndProc extends StdCallCallback {
            long callback(Pointer hwnd, int message, Pointer wParam, Pointer lParam);
        }

        boolean EnumWindows(EnumWindowsProc callback, Pointer lParam);

        int GetWindowThreadProcessId(Pointer hwnd, IntByReference pid);

        int GetWindowTextW(Pointer hwnd, char[] buffer, int maxCount);

        int GetClassNameW(Pointer hwnd, char[] buffer, int maxCount);

        int GetDpiForWindow(Pointer hwnd);

        boolean IsIconic(Pointer hwnd);

        boolean IsZoomed(Pointer hwnd);

        long GetWindowLongPtrW(Pointer hwnd, int index);

        long SetWindowLongPtrW(Pointer hwnd, int index, long value);

        long CallWindowProcW(long previous, Pointer hwnd, int message, Pointer wParam, Pointer lParam);

        boolean GetWindowRect(Pointer hwnd, Memory rect);

        boolean SetWindowPos(Pointer hwnd, Pointer after, int x, int y, int width, int height, int flags);
    }
}
