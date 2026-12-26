package ru.macstudio.colorpicker.app;

import java.awt.BorderLayout;
import java.awt.GraphicsEnvironment;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.OverlayLayout;
import javax.swing.SwingUtilities;

import ru.macstudio.colorpicker.data.asset.StandGeometryBinarySource;
import ru.macstudio.colorpicker.data.json.JsonColorStateRepository;
import ru.macstudio.colorpicker.data.palette.BuiltInPaletteSource;
import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.domain.port.ColorStateRepository;
import ru.macstudio.colorpicker.domain.service.AssignmentService;
import ru.macstudio.colorpicker.domain.service.ColorSelectionService;
import ru.macstudio.colorpicker.domain.service.PaletteService;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerController;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.presentation.view.StandControlsBar;
import ru.macstudio.colorpicker.presentation.view.StandRenderPanel;

/** Тест-стенд T0: окно с панелью визуализации. Клик по модели показывает, что найдено. */
public final class StandSpikeRunner {
    public int run(CliOptions options, PrintStream err) {
        if (GraphicsEnvironment.isHeadless()) {
            err.println("--stand-spike требует экран");
            return 1;
        }
        PaletteService paletteService = new PaletteService(new BuiltInPaletteSource());
        ColorStateRepository repository = new JsonColorStateRepository(
                Path.of(System.getProperty("java.io.tmpdir"), "colorpicker_stand_spike.json"), paletteService);
        ColorSelectionService selection = new ColorSelectionService(repository, paletteService);
        ColorPickerController controller = new ColorPickerController(selection, paletteService,
                new AssignmentService(), selection.loadOrDefault());
        CountDownLatch closed = new CountDownLatch(1);
        try {
            SwingUtilities.invokeAndWait(() -> {
                UiTheme.setup();
                StandGeometry geometry = options.testGeometry()
                        ? StandTestGeometry.create() : new StandGeometryBinarySource().load();
                StandRenderPanel panel = new StandRenderPanel(geometry, null,
                        target -> JOptionPane.showMessageDialog(null, "Клик по вырезу: " + target));
                panel.update(controller.viewModel());
                JFrame frame = new JFrame("Stand spike (T0/T3)");
                frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                JPanel view = new JPanel();
                view.setLayout(new OverlayLayout(view));
                panel.setAlignmentX(0.5f);
                panel.setAlignmentY(1.0f);
                panel.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
                StandControlsBar bar = new StandControlsBar(panel, () -> {
                });
                bar.setAlignmentX(0.5f);
                bar.setAlignmentY(1.0f);
                bar.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, 32));
                view.add(bar);
                view.add(panel);
                frame.add(view, BorderLayout.CENTER);
                frame.setSize(1250, 330);
                frame.setLocationRelativeTo(null);
                frame.addWindowListener(new WindowAdapter() {
                    @Override
                    public void windowClosed(WindowEvent e) {
                        panel.dispose();
                        closed.countDown();
                    }
                });
                frame.setVisible(true);
            });
            closed.await();
            return 0;
        } catch (Exception ex) {
            err.println("stand-spike: " + ex);
            return 1;
        }
    }
}
