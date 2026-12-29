package ru.macstudio.colorpicker.presentation.view;

import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Window;
import java.util.Locale;

import com.sun.jna.CallbackReference;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.StdCallLibrary.StdCallCallback;
import com.sun.jna.win32.W32APIOptions;

/**
 * Обработка минимума окна как в MFC: подписка на {@code WM_GETMINMAXINFO} (аналог
 * {@code ON_WM_GETMINMAXINFO} / {@code CWnd::OnGetMinMaxInfo}). Сначала вызывается штатный
 * обработчик окна, затем в {@code MINMAXINFO.ptMinTrackSize} записывается логический минимум
 * контента в физических пикселях монитора ({@code ceil(logical * dpi / 96)}): JDK передаёт
 * {@code setMinimumSize} в нативный peer без масштаба HiDPI. Система применяет ограничение до
 * перетаскивания, поэтому задержек и таймеров нет; остальные сообщения не перехватываются.
 */
public final class WindowsResizeGuard {

    private static final boolean ENABLED =
            Boolean.parseBoolean(System.getProperty("colorpicker.resizeGuard", "true"));
    private static final int GWLP_WNDPROC = -4;
    private static final int WM_GETMINMAXINFO = 0x0024;
    private static final int WM_NCDESTROY = 0x0082;
    private static final int MINMAXINFO_MIN_TRACK_X = 24;
    private static final int MINMAXINFO_MIN_TRACK_Y = 28;

    private volatile int logicalMinWidth;
    private volatile int logicalMinHeight;
    private Pointer hwnd;
    private long previousProc;
    private User32.WndProc callback;
    private boolean attached;

    /** Подписать окно на WM_GETMINMAXINFO после появления его HWND. */
    public void attach(Window window) {
        if (!ENABLED || !isWindows() || window == null || attached) {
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
        if (User32.API.SetWindowLongPtrW(found, GWLP_WNDPROC, Pointer.nativeValue(callbackPointer)) == 0L) {
            return;
        }
        hwnd = found;
        previousProc = proc;
        callback = procCallback;
        attached = true;
    }

    /** Логический минимум окна (включая декорации); читается из WM_GETMINMAXINFO без Swing. */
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

    /** Записать минимум в ptMinTrackSize, не уменьшая системный минимум окна. */
    public static void applyMinimumTrackSize(int[] trackXY, int minWidth, int minHeight) {
        if (trackXY == null || trackXY.length < 2) {
            return;
        }
        trackXY[0] = Math.max(trackXY[0], Math.max(1, minWidth));
        trackXY[1] = Math.max(trackXY[1], Math.max(1, minHeight));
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
            if (title != null && title.equals(new String(windowTitle, 0, titleLength))) {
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
            if (message == WM_GETMINMAXINFO) {
                try {
                    onGetMinMaxInfo(windowHandle, lParam);
                } catch (RuntimeException ignored) {
                    // Нативный WndProc не должен бросать исключения в систему.
                }
            }
            return result;
        }
    }

    /** Аналог CWnd::OnGetMinMaxInfo: после штатного обработчика задать ptMinTrackSize. */
    private void onGetMinMaxInfo(Pointer windowHandle, Pointer info) {
        Dimension minimum = physicalMinimum(logicalMinWidth, logicalMinHeight, dpiOf(windowHandle));
        int[] track = {info.getInt(MINMAXINFO_MIN_TRACK_X), info.getInt(MINMAXINFO_MIN_TRACK_Y)};
        applyMinimumTrackSize(track, minimum.width, minimum.height);
        info.setInt(MINMAXINFO_MIN_TRACK_X, track[0]);
        info.setInt(MINMAXINFO_MIN_TRACK_Y, track[1]);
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

        long GetWindowLongPtrW(Pointer hwnd, int index);

        long SetWindowLongPtrW(Pointer hwnd, int index, long value);

        long CallWindowProcW(long previous, Pointer hwnd, int message, Pointer wParam, Pointer lParam);
    }
}
