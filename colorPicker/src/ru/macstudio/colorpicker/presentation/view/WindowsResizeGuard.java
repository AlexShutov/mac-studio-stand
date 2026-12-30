package ru.macstudio.colorpicker.presentation.view;

import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Window;
import java.util.Locale;

import com.sun.jna.CallbackReference;
import com.sun.jna.Function;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.StdCallLibrary.StdCallCallback;
import com.sun.jna.win32.W32APIOptions;

/**
 * Обработка минимума окна как в MFC: подписка на {@code WM_GETMINMAXINFO} через
 * {@code comctl32} subclass ({@code SetWindowSubclass/DefSubclassProc/RemoveWindowSubclass},
 * аналог {@code ON_WM_GETMINMAXINFO} / {@code CWnd::OnGetMinMaxInfo}). Сначала вызывается штатная
 * цепочка окна ({@code DefSubclassProc}), затем в {@code MINMAXINFO.ptMinTrackSize} записывается
 * логический минимум контента в физических пикселях монитора ({@code ceil(logical * dpi / 96)}):
 * JDK передаёт {@code setMinimumSize} в нативный peer без масштаба HiDPI. Система применяет
 * ограничение до перетаскивания, поэтому задержек и таймеров нет; остальные сообщения проходят
 * штатной цепочкой без изменений.
 */
public final class WindowsResizeGuard {

    private static final boolean ENABLED =
            Boolean.parseBoolean(System.getProperty("colorpicker.resizeGuard", "true"));
    private static final int WM_GETMINMAXINFO = 0x0024;
    private static final int WM_NCDESTROY = 0x0082;
    private static final int MINMAXINFO_MIN_TRACK_X = 24;
    private static final int MINMAXINFO_MIN_TRACK_Y = 28;
    private static final long SUBCLASS_ID = 1L;
    private static final int ORDINAL_SET_WINDOW_SUBCLASS = 410;
    private static final int ORDINAL_REMOVE_SUBCLASS = 412;
    private static final int ORDINAL_DEF_SUBCLASS_PROC = 413;

    private volatile int logicalMinWidth;
    private volatile int logicalMinHeight;
    private volatile Pointer hwnd;
    private volatile SubclassProc callback;
    private volatile boolean attached;
    private Pointer procPointer;
    private Comctl32 comctl32;
    private Function setFunction;
    private Function removeFunction;
    private Function defFunction;

    /** Подписать окно на WM_GETMINMAXINFO после появления его HWND. */
    public void attach(Window window) {
        if (!ENABLED || !isWindows() || window == null || attached) {
            return;
        }
        try {
            Pointer found = findWindow(window);
            if (found == null) {
                return;
            }
            SubclassProc procCallback = new SubclassProcImpl();
            Pointer callbackPointer = CallbackReference.getFunctionPointer(procCallback);
            boolean subscribed;
            Comctl32 loaded = null;
            Function setOrdinal = null;
            Function removeOrdinal = null;
            Function defOrdinal = null;
            try {
                loaded = Native.load("comctl32", Comctl32.class, W32APIOptions.DEFAULT_OPTIONS);
                subscribed = loaded.SetWindowSubclass(found, callbackPointer, SUBCLASS_ID, Pointer.NULL);
            } catch (UnsatisfiedLinkError error) {
                loaded = null;
                Kernel32 kernel = Native.load("kernel32", Kernel32.class, W32APIOptions.DEFAULT_OPTIONS);
                Pointer module = kernel.GetModuleHandleW("comctl32.dll");
                if (module == null) {
                    module = kernel.LoadLibraryW("comctl32.dll");
                }
                if (module == null) {
                    return;
                }
                setOrdinal = ordinalFunction(kernel, module, ORDINAL_SET_WINDOW_SUBCLASS);
                removeOrdinal = ordinalFunction(kernel, module, ORDINAL_REMOVE_SUBCLASS);
                defOrdinal = ordinalFunction(kernel, module, ORDINAL_DEF_SUBCLASS_PROC);
                if (setOrdinal == null) {
                    return;
                }
                subscribed = setOrdinal.invokeInt(new Object[] {
                        found, callbackPointer, SUBCLASS_ID, Pointer.NULL}) != 0;
            }
            if (!subscribed) {
                return;
            }
            comctl32 = loaded;
            setFunction = setOrdinal;
            removeFunction = removeOrdinal;
            defFunction = defOrdinal;
            procPointer = callbackPointer;
            hwnd = found;
            callback = procCallback;
            attached = true;
        } catch (Throwable ignored) {
            // Сбой JNA: guard выключен, минимум остаётся на Swing setMinimumSize и holder.
        }
    }

    /** Логический минимум окна (включая декорации); читается из WM_GETMINMAXINFO без Swing. */
    public void setLogicalMinimum(int width, int height) {
        logicalMinWidth = Math.max(1, width);
        logicalMinHeight = Math.max(1, height);
    }

    /** Отписаться при закрытии окна; RemoveWindowSubclass вызывается строго один раз. */
    public void detach() {
        removeSubclassOnce(hwnd);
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

    private static Function ordinalFunction(Kernel32 kernel, Pointer module, int ordinal) {
        Pointer address = kernel.GetProcAddress(module, new Pointer(ordinal));
        return address == null ? null : Function.getFunction(address, Function.ALT_CONVENTION);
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

    private long defSubclassProc(Pointer windowHandle, int message, Pointer wParam, Pointer lParam) {
        Comctl32 api = comctl32;
        if (api != null) {
            return api.DefSubclassProc(windowHandle, message, wParam, lParam);
        }
        Function fn = defFunction;
        if (fn == null) {
            throw new IllegalStateException("comctl32 DefSubclassProc не загружен");
        }
        return fn.invokeLong(new Object[] {windowHandle, message, wParam, lParam});
    }

    private synchronized void removeSubclassOnce(Pointer windowHandle) {
        if (!attached || windowHandle == null) {
            return;
        }
        attached = false;
        try {
            Comctl32 api = comctl32;
            if (api != null) {
                api.RemoveWindowSubclass(windowHandle, procPointer, SUBCLASS_ID);
            } else if (removeFunction != null) {
                removeFunction.invokeInt(new Object[] {windowHandle, procPointer, SUBCLASS_ID});
            }
        } catch (Throwable ignored) {
            // Нативный колбэк не должен бросать исключения в систему.
        }
        hwnd = null;
    }

    private final class SubclassProcImpl implements SubclassProc {
        @Override
        public long callback(Pointer windowHandle, int message, Pointer wParam, Pointer lParam,
                             long id, Pointer refData) {
            long result;
            try {
                result = defSubclassProc(windowHandle, message, wParam, lParam);
            } catch (Throwable thrown) {
                result = 0L;
            }
            try {
                if (message == WM_NCDESTROY) {
                    removeSubclassOnce(windowHandle);
                } else if (message == WM_GETMINMAXINFO && attached && lParam != null) {
                    onGetMinMaxInfo(windowHandle, lParam);
                }
            } catch (Throwable ignored) {
                // Нативный колбэк не должен бросать исключения в систему.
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

    private interface SubclassProc extends StdCallCallback {
        long callback(Pointer hwnd, int msg, Pointer wParam, Pointer lParam, long id, Pointer refData);
    }

    private interface Comctl32 extends StdCallLibrary {
        boolean SetWindowSubclass(Pointer hwnd, Pointer proc, long id, Pointer refData);

        long DefSubclassProc(Pointer hwnd, int msg, Pointer wParam, Pointer lParam);

        boolean RemoveWindowSubclass(Pointer hwnd, Pointer proc, long id);
    }

    private interface Kernel32 extends StdCallLibrary {
        Pointer GetModuleHandleW(String moduleName);

        Pointer LoadLibraryW(String fileName);

        Pointer GetProcAddress(Pointer module, Pointer procName);
    }

    private interface User32 extends StdCallLibrary {
        User32 API = Native.load("user32", User32.class, W32APIOptions.DEFAULT_OPTIONS);

        interface EnumWindowsProc extends StdCallCallback {
            boolean callback(Pointer hwnd, Pointer lParam);
        }

        boolean EnumWindows(EnumWindowsProc callback, Pointer lParam);

        int GetWindowThreadProcessId(Pointer hwnd, IntByReference pid);

        int GetWindowTextW(Pointer hwnd, char[] buffer, int maxCount);

        int GetClassNameW(Pointer hwnd, char[] buffer, int maxCount);

        int GetDpiForWindow(Pointer hwnd);
    }
}
