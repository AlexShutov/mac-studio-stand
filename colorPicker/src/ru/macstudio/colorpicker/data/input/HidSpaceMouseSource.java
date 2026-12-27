package ru.macstudio.colorpicker.data.input;

import java.util.Arrays;
import java.util.List;

import org.hid4java.HidDevice;
import org.hid4java.HidServices;
import org.hid4java.HidServicesSpecification;

import ru.macstudio.colorpicker.domain.model.SpaceMouseSample;
import ru.macstudio.colorpicker.domain.port.SpaceMouseSource;

/**
 * Прямой HID-источник SpaceMouse: фильтр VID 256F/046D + usage page 1/usage 8, неэксклюзивное открытие,
 * демон-поток читает с таймаутом 10 мс и публикует последний отсчёт; при исчезновении устройства
 * закрывает его и пересканирует через ~2 с. Ошибки не показываются модально — хранятся в lastError.
 */
public final class HidSpaceMouseSource implements SpaceMouseSource {
    private static final long RESCAN_DELAY_MS = 2000L;
    private static final int READ_TIMEOUT_MS = 10;
    private static final int READ_BUFFER_BYTES = 64;

    private volatile boolean running;
    private volatile boolean available;
    private volatile SpaceMouseSample latest;
    private volatile String deviceName = "";
    private volatile String lastError = "";
    private Thread worker;

    @Override
    public synchronized void start() {
        if (running) {
            return;
        }
        running = true;
        worker = new Thread(this::loop, "spacemouse-hid");
        worker.setDaemon(true);
        worker.start();
    }

    @Override
    public synchronized void stop() {
        if (!running && worker == null) {
            return;
        }
        running = false;
        Thread thread = worker;
        worker = null;
        if (thread != null) {
            thread.interrupt();
            try {
                thread.join(1000L);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }
        available = false;
        deviceName = "";
        latest = null;
    }

    @Override
    public boolean available() {
        return available;
    }

    @Override
    public SpaceMouseSample latest() {
        return latest;
    }

    @Override
    public String deviceName() {
        return deviceName;
    }

    @Override
    public String lastError() {
        return lastError;
    }

    private void loop() {
        float x = 0f;
        float y = 0f;
        float z = 0f;
        float pitch = 0f;
        float roll = 0f;
        float yaw = 0f;
        int buttons = 0;
        while (running) {
            HidServices services = null;
            HidDevice device = null;
            try {
                HidServicesSpecification specification = new HidServicesSpecification();
                specification.setAutoStart(false);
                specification.setAutoShutdown(false);
                specification.setAutoDataRead(false);
                services = new HidServices(specification);
                services.scan();
                device = findDevice(services.getAttachedHidDevices());
                if (device == null) {
                    available = false;
                    deviceName = "";
                    latest = null;
                    sleepRescan();
                    continue;
                }
                if (!device.open()) {
                    if (lastError.isEmpty()) {
                        lastError = "SpaceMouse: не удалось открыть устройство (" + device.getLastErrorMessage() + ")";
                    }
                    available = false;
                    deviceName = "";
                    latest = null;
                    sleepRescan();
                    continue;
                }
                boolean legacy = device.getVendorId() == SpaceMouseReportParser.VENDOR_LOGITECH;
                deviceName = device.getPath() == null ? "SpaceMouse" : device.getPath();
                lastError = "";
                x = 0f;
                y = 0f;
                z = 0f;
                pitch = 0f;
                roll = 0f;
                yaw = 0f;
                buttons = 0;
                available = true;
                byte[] buffer = new byte[READ_BUFFER_BYTES];
                while (running) {
                    int count = device.read(buffer, READ_TIMEOUT_MS);
                    if (count < 0) {
                        break;
                    }
                    if (count > 0) {
                        byte[] report = count == buffer.length ? buffer.clone() : Arrays.copyOf(buffer, count);
                        SpaceMouseReportParser.Report parsed = SpaceMouseReportParser.parse(report);
                        if (legacy && parsed.hasAxes() && parsed.reportId() == 1) {
                            x = parsed.x();
                            y = parsed.y();
                            z = parsed.z();
                        } else if (legacy && parsed.hasAxes() && parsed.reportId() == 2) {
                            pitch = parsed.pitch();
                            roll = parsed.roll();
                            yaw = parsed.yaw();
                        } else if (!legacy && parsed.hasAxes() && parsed.reportId() == 1) {
                            x = parsed.x();
                            y = parsed.y();
                            z = parsed.z();
                            pitch = parsed.pitch();
                            roll = parsed.roll();
                            yaw = parsed.yaw();
                        } else if (!legacy && parsed.hasButtons()) {
                            buttons = parsed.buttons();
                        } else {
                            continue;
                        }
                        latest = new SpaceMouseSample(System.nanoTime(), x, y, z, pitch, roll, yaw, buttons);
                    }
                }
                try {
                    device.close();
                } catch (RuntimeException ex) {
                    // устройство уже исчезло — ниже пересканируем
                }
                device = null;
                available = false;
                deviceName = "";
                latest = null;
            } catch (Throwable failure) {
                available = false;
                deviceName = "";
                latest = null;
                if (lastError.isEmpty()) {
                    String message = failure.getMessage();
                    lastError = "SpaceMouse: " + (message == null || message.isEmpty()
                            ? failure.getClass().getSimpleName() : message);
                }
            } finally {
                if (device != null) {
                    try {
                        device.close();
                    } catch (Throwable ignored) {
                        // закрытие при сбое не должно останавливать демон-поток
                    }
                }
                if (services != null) {
                    try {
                        services.shutdown();
                    } catch (Throwable ignored) {
                        // остановка службы при сбое не должна ронять поток
                    }
                }
            }
            if (running) {
                sleepRescan();
            }
        }
        available = false;
        deviceName = "";
        latest = null;
    }

    private static HidDevice findDevice(List<HidDevice> devices) {
        if (devices == null) {
            return null;
        }
        for (HidDevice device : devices) {
            if (SpaceMouseReportParser.supportedDevice(device.getVendorId(), device.getUsagePage(), device.getUsage())) {
                return device;
            }
        }
        return null;
    }

    private static void sleepRescan() {
        try {
            Thread.sleep(RESCAN_DELAY_MS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
