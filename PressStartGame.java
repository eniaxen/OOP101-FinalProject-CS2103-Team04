import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import javax.sound.sampled.*;
import java.io.*;
import java.nio.file.*;

/**
 * Press Start 2P - animated Java edition.
 * Each scene is an animated GIF segment extracted from the supplied reference MP4; each GIF plays once and holds its final frame.
 * The original reference soundtrack (music and effects) is played continuously.
 * Click / SPACE / ENTER / RIGHT = next scene; LEFT = previous; M = mute; ESC = exit.
 */
public class PressStartGame extends JFrame {
    private final StoryPanel panel;
    public PressStartGame() {
        super("Press Start 2P");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);
        panel = new StoryPanel();
        setContentPane(panel);
        pack();
        setLocationRelativeTo(null);
        setVisible(true);
        panel.requestFocusInWindow();
    }

    private static File assetFile(String relative) {
        File direct = new File(relative);
        if (direct.exists()) return direct;
        File nested = new File("PressStart2PGame_Continuous", relative);
        if (nested.exists()) return nested;
        return direct;
    }

    private class StoryPanel extends JPanel {
        private static final int VIDEO_W = 1920, VIDEO_H = 1080;
        private static final int SCENE_COUNT = 24;
        private final Image[] scenes = new Image[SCENE_COUNT];
        private int index = 0;
        private Image previous;
        private long transitionStart = 0;
        private static final int TRANSITION_MS = 420;
        private final Timer repaintTimer;
        private Clip soundtrack;
        private boolean muted = false;

        StoryPanel() {
            setPreferredSize(new Dimension(1280, 720));
            setBackground(Color.BLACK);
            setFocusable(true);
            loadScenes();
            loadSoundtrack();
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) { advance(); }
            });
            addKeyListener(new KeyAdapter() {
                @Override public void keyPressed(KeyEvent e) {
                    switch (e.getKeyCode()) {
                        case KeyEvent.VK_ESCAPE: closeGame(); break;
                        case KeyEvent.VK_SPACE:
                        case KeyEvent.VK_ENTER:
                        case KeyEvent.VK_RIGHT: advance(); break;
                        case KeyEvent.VK_LEFT: goBack(); break;
                        case KeyEvent.VK_M: toggleMute(); break;
                    }
                }
            });
            repaintTimer = new Timer(16, e -> repaint());
            repaintTimer.start();
        }

        private void loadScenes() {
            for (int i = 0; i < SCENE_COUNT; i++) {
                File f = assetFile(String.format("scenes/scene_%02d.gif", i + 1));
                if (!f.isFile()) throw new IllegalStateException("Missing animated scene: " + f.getPath());
                scenes[i] = new ImageIcon(f.getPath()).getImage();
            }
        }

        private void loadSoundtrack() {
            File f = assetFile("assets/reference_soundtrack.wav");
            if (!f.isFile()) {
                System.err.println("Soundtrack not found: " + f.getAbsolutePath());
                return;
            }
            try (AudioInputStream in = AudioSystem.getAudioInputStream(f)) {
                soundtrack = AudioSystem.getClip();
                soundtrack.open(in);
                soundtrack.loop(Clip.LOOP_CONTINUOUSLY);
                soundtrack.start();
            } catch (Exception ex) {
                System.err.println("Could not start soundtrack: " + ex.getMessage());
                ex.printStackTrace();
            }
        }

        private void toggleMute() {
            muted = !muted;
            if (soundtrack != null) {
                if (muted) soundtrack.stop();
                else soundtrack.start();
            }
            requestFocusInWindow();
        }

        private void advance() {
            if (index >= SCENE_COUNT - 1) return;
            previous = scenes[index];
            index++;
            transitionStart = System.currentTimeMillis();
            repaint();
            requestFocusInWindow();
        }

        private void goBack() {
            if (index <= 0) return;
            previous = scenes[index];
            index--;
            transitionStart = System.currentTimeMillis();
            repaint();
            requestFocusInWindow();
        }

        private void drawCover(Graphics2D g, Image image, int x, int y, int w, int h) {
            int iw = image.getWidth(this), ih = image.getHeight(this);
            if (iw <= 0 || ih <= 0) return;
            double scale = Math.max((double) w / iw, (double) h / ih);
            int dw = (int)Math.round(iw * scale), dh = (int)Math.round(ih * scale);
            int dx = x + (w - dw) / 2, dy = y + (h - dh) / 2;
            g.drawImage(image, dx, dy, dw, dh, this);
        }

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int vw = getWidth(), vh = getHeight();
            double scale = Math.min((double)vw / VIDEO_W, (double)vh / VIDEO_H);
            int dw = (int)Math.round(VIDEO_W * scale), dh = (int)Math.round(VIDEO_H * scale);
            int x = (vw - dw) / 2, y = (vh - dh) / 2;
            long elapsed = System.currentTimeMillis() - transitionStart;
            float alpha = transitionStart == 0 ? 1f : Math.min(1f, elapsed / (float)TRANSITION_MS);

            if (previous != null && alpha < 1f) {
                drawCover(g, previous, x, y, dw, dh);
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
                drawCover(g, scenes[index], x, y, dw, dh);
                g.setComposite(AlphaComposite.SrcOver);
            } else {
                drawCover(g, scenes[index], x, y, dw, dh);
                previous = null;
            }
            g.dispose();
        }

        private void closeGame() {
            repaintTimer.stop();
            if (soundtrack != null) { soundtrack.stop(); soundtrack.close(); }
            dispose();
            System.exit(0);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new PressStartGame());
    }
}
