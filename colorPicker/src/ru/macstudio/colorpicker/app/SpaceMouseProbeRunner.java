package ru.macstudio.colorpicker.app;

import java.io.PrintStream;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.hid4java.HidDevice;
import org.hid4java.HidServices;
import org.hid4java.HidServicesSpecification;

import ru.macstudio.colorpicker.data.input.SpaceMouseReportParser;

/** CLI-проба SpaceMouse: перечисляет HID-интерфейсы, дескриптор и печатает живые сырые/нормализованные оси. */
public final class SpaceMouseProbeRunner {
    private static final float DEFAULT_SECONDS = 5f;
    private static final float MAX_SECONDS = 120f;

    public int run(CliOptions options, PrintStream out, PrintStream err) {
        float seconds = DEFAULT_SECONDS;
        if (options.spaceMouseSeconds() != null) {
            try {
                seconds = Float.parseFloat(options.spaceMouseSeconds().trim().replace(',', '.'));
            } catch (NumberFormatException ex) {
                err.println("Не число секунд для --spacemouse-probe: " + options.spaceMouseSeconds());
                return 1;
            }
            if (!(seconds > 0f) || seconds > MAX_SECONDS) {
                err.println("Секунды --spacemouse-probe должны быть в (0; " + (int) MAX_SECONDS + "]");
                return 1;
            }
        }
        HidServices services = null;
        HidDevice target = null;
        try {
            HidServicesSpecification specification = new HidServicesSpecification();
            specification.setAutoStart(false);
            specification.setAutoShutdown(false);
            specification.setAutoDataRead(false);
            services = new HidServices(specification);
            services.scan();
            List<HidDevice> devices = services.getAttachedHidDevices();
            out.println("HID interfaces: " + devices.size());
            for (HidDevice device : devices) {
                boolean supported = SpaceMouseReportParser.supportedDevice(
                        device.getVendorId(), device.getUsagePage(), device.getUsage());
                out.println(String.format(Locale.ROOT,
                        "%s VID_%04X&PID_%04X usagePage=0x%X usage=0x%X iface=%d path=%s",
                        supported ? "[SpaceMouse]" : "            ",
                        device.getVendorId(), device.getProductId(), device.getUsagePage(), device.getUsage(),
                        device.getInterfaceNumber(), device.getPath()));
                if (supported && target == null) {
                    target = device;
                }
            }
            if (target == null) {
                out.println("SpaceMouse не найден (ожидается VID 256F/046D, usage page 1, usage 8).");
                return 0;
            }
            if (!target.open()) {
                err.println("SpaceMouse найден, но не открыт: " + target.getLastErrorMessage());
                return 1;
            }
            byte[] descriptor = new byte[512];
            int descriptorLength = target.getReportDescriptor(descriptor);
            out.println("SpaceMouse открыт: path=" + target.getPath() + " descriptor=" + descriptorLength + " bytes");
            if (descriptorLength > 0) {
                StringBuilder hex = new StringBuilder();
                for (int i = 0; i < Math.min(descriptorLength, descriptor.length); i++) {
                    hex.append(String.format(Locale.ROOT, "%02X", descriptor[i] & 0xFF));
                }
                out.println("descriptor hex: " + hex);
            }
            out.println("Двигайте SpaceMouse " + String.format(Locale.ROOT, "%.1f", seconds)
                    + " с; в покое устройство отчётов не шлёт. Отчёты (сырые / нормализованные):");
            byte[] buffer = new byte[64];
            long deadline = System.nanoTime() + (long) (seconds * 1_000_000_000.0);
            int reports = 0;
            while (System.nanoTime() < deadline) {
                int count = target.read(buffer, 10);
                if (count < 0) {
                    out.println("Чтение прервано: " + target.getLastErrorMessage());
                    break;
                }
                if (count <= 0) {
                    continue;
                }
                reports++;
                byte[] report = Arrays.copyOf(buffer, count);
                SpaceMouseReportParser.Report parsed = SpaceMouseReportParser.parse(report);
                String rawHex = hex(report);
                if (parsed.hasAxes() && parsed.reportId() == 1 && !parsed.legacyPartial()) {
                    out.println(String.format(Locale.ROOT,
                            "ID1 %s | raw x=%d y=%d z=%d pitch=%d roll=%d yaw=%d | norm x=%.3f y=%.3f z=%.3f pitch=%.3f roll=%.3f yaw=%.3f",
                            rawHex, SpaceMouseReportParser.rawInt16(report, 1), SpaceMouseReportParser.rawInt16(report, 3),
                            SpaceMouseReportParser.rawInt16(report, 5), SpaceMouseReportParser.rawInt16(report, 7),
                            SpaceMouseReportParser.rawInt16(report, 9), SpaceMouseReportParser.rawInt16(report, 11),
                            parsed.x(), parsed.y(), parsed.z(), parsed.pitch(), parsed.roll(), parsed.yaw()));
                } else if (parsed.hasAxes() && parsed.legacyPartial()) {
                    if (parsed.reportId() == 1) {
                        out.println(String.format(Locale.ROOT,
                                "ID1 %s | raw x=%d y=%d z=%d | norm x=%.3f y=%.3f z=%.3f",
                                rawHex, SpaceMouseReportParser.rawInt16(report, 1), SpaceMouseReportParser.rawInt16(report, 3),
                                SpaceMouseReportParser.rawInt16(report, 5), parsed.x(), parsed.y(), parsed.z()));
                    } else {
                        out.println(String.format(Locale.ROOT,
                                "ID2 %s | raw pitch=%d roll=%d yaw=%d | norm pitch=%.3f roll=%.3f yaw=%.3f",
                                rawHex, SpaceMouseReportParser.rawInt16(report, 1), SpaceMouseReportParser.rawInt16(report, 3),
                                SpaceMouseReportParser.rawInt16(report, 5), parsed.pitch(), parsed.roll(), parsed.yaw()));
                    }
                } else if (parsed.hasButtons()) {
                    out.println(String.format(Locale.ROOT, "ID3 %s | buttons=0x%X (%s)", rawHex, parsed.buttons(),
                            parsed.buttons() == 0 ? "отпущены" : "нажаты"));
                } else {
                    out.println("other " + rawHex);
                }
            }
            if (reports == 0) {
                out.println("Отчётов нет за " + String.format(Locale.ROOT, "%.1f", seconds)
                        + " с — устройство в покое или не двигалось.");
            } else {
                out.println("Отчётов получено: " + reports);
            }
            return 0;
        } catch (Throwable failure) {
            String message = failure.getMessage();
            err.println("Ошибка SpaceMouse: " + (message == null || message.isEmpty()
                    ? failure.getClass().getSimpleName() : message));
            return 1;
        } finally {
            if (target != null) {
                try {
                    target.close();
                } catch (Throwable ignored) {
                    // закрытие после пробы не должно маскировать результат
                }
            }
            if (services != null) {
                try {
                    services.shutdown();
                } catch (Throwable ignored) {
                    // остановка служб после пробы безопасна
                }
            }
        }
    }

    private static String hex(byte[] data) {
        StringBuilder text = new StringBuilder();
        for (byte value : data) {
            text.append(String.format(Locale.ROOT, "%02X", value & 0xFF));
        }
        return text.toString();
    }
}
