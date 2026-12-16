import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Part 1 - Project 2: Snake game.
 *
 * Concepts: game loop (javax.swing.Timer), KeyListener, collision detection,
 * Graphics2D drawing, JFrame/JPanel organisation.
 * Extras: levels with increasing speed + obstacles, sound effects, saved high scores.
 *
 * Controls: Arrow keys / WASD = move, P = pause, ENTER = restart after game over.
 */
public class SnakeGame extends JFrame {

    public SnakeGame() {
        super("Snake  -  Arrows/WASD to move, P to pause");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        add(new GamePanel());
        pack();
        setResizable(false);
        setLocationRelativeTo(null);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new SnakeGame().setVisible(true));
    }
}

/** The game board: model + game loop + rendering + input, in one JPanel. */
class GamePanel extends JPanel implements ActionListener, KeyListener {

    static final int CELL = 24, COLS = 26, ROWS = 24, HUD = 44;
    static final int WIDTH = COLS * CELL, HEIGHT = ROWS * CELL + HUD;
    static final int FOODS_PER_LEVEL = 5;
    static final int MAX_OBSTACLES = 60;
    static final Path SCORE_FILE = Paths.get("snake_highscores.txt");

    private final Deque<Point> snake = new ArrayDeque<>();       // first = head
    private final Set<Point> obstacles = new HashSet<>();
    private final List<Integer> highScores = new ArrayList<>();
    private final Random rnd = new Random();
    private final Timer timer;

    private Point food;
    private int dx, dy;              // direction used by the last move
    private int nextDx, nextDy;      // direction requested by the player
    private int score, level, eaten;
    private boolean paused, gameOver;

    GamePanel() {
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setBackground(new Color(0x14161F));
        setFocusable(true);
        addKeyListener(this);

        loadScores();
        timer = new Timer(delayFor(1), this);   // the game loop
        newGame();
    }

    // ================= Game state =================

    private static int delayFor(int level) {
        return Math.max(50, 140 - (level - 1) * 12);    // faster each level
    }

    private void newGame() {
        snake.clear();
        obstacles.clear();
        for (int i = 0; i < 3; i++) snake.addLast(new Point(COLS / 2 - i, ROWS / 2));
        dx = nextDx = 1;
        dy = nextDy = 0;
        score = 0;
        level = 1;
        eaten = 0;
        paused = false;
        gameOver = false;
        placeFood();
        timer.setDelay(delayFor(level));
        timer.restart();
    }

    private void placeFood() {
        Point p;
        do {
            p = new Point(rnd.nextInt(COLS), rnd.nextInt(ROWS));
        } while (snake.contains(p) || obstacles.contains(p));
        food = p;
    }

    private void addObstacles(int count) {
        Point head = snake.peekFirst();
        while (count > 0 && obstacles.size() < MAX_OBSTACLES) {
            Point p = new Point(rnd.nextInt(COLS), rnd.nextInt(ROWS));
            boolean nearHead = Math.abs(p.x - head.x) + Math.abs(p.y - head.y) < 5;
            if (nearHead || snake.contains(p) || obstacles.contains(p) || p.equals(food)) continue;
            obstacles.add(p);
            count--;
        }
    }

    private void levelUp() {
        level++;
        timer.setDelay(delayFor(level));
        addObstacles(3);
        Sound.levelUp();
    }

    /** One tick of the game loop. */
    @Override
    public void actionPerformed(ActionEvent e) {
        if (!paused && !gameOver) step();
        repaint();
    }

    private void step() {
        dx = nextDx;
        dy = nextDy;
        Point head = snake.peekFirst();
        Point next = new Point(head.x + dx, head.y + dy);
        boolean grows = next.equals(food);

        // --- collision detection ---
        boolean hitWall = next.x < 0 || next.x >= COLS || next.y < 0 || next.y >= ROWS;
        boolean hitSelf = snake.contains(next) && !(next.equals(snake.peekLast()) && !grows);
        if (hitWall || hitSelf || obstacles.contains(next)) {
            endGame();
            return;
        }

        snake.addFirst(next);
        if (grows) {
            score += 10 * level;
            eaten++;
            Sound.eat();
            if (eaten % FOODS_PER_LEVEL == 0) levelUp();
            placeFood();
        } else {
            snake.removeLast();
        }
    }

    private void endGame() {
        gameOver = true;
        timer.stop();
        Sound.gameOver();
        if (score > 0) saveScore();
        repaint();
    }

    // ================= High scores =================

    private void loadScores() {
        try {
            for (String line : Files.readAllLines(SCORE_FILE)) highScores.add(Integer.parseInt(line.trim()));
        } catch (IOException | NumberFormatException ignored) { }
        highScores.sort(Collections.reverseOrder());
    }

    private void saveScore() {
        highScores.add(score);
        highScores.sort(Collections.reverseOrder());
        while (highScores.size() > 5) highScores.remove(highScores.size() - 1);
        try {
            Files.write(SCORE_FILE, highScores.stream().map(String::valueOf).collect(Collectors.toList()));
        } catch (IOException ignored) { }
    }

    // ================= Rendering =================

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        drawHud(g2);
        g2.translate(0, HUD);                       // board coordinates start below the HUD

        g2.setColor(new Color(255, 255, 255, 12));  // subtle grid
        for (int x = 0; x <= COLS; x++) g2.drawLine(x * CELL, 0, x * CELL, ROWS * CELL);
        for (int y = 0; y <= ROWS; y++) g2.drawLine(0, y * CELL, COLS * CELL, y * CELL);

        g2.setColor(new Color(0x7A7F93));           // obstacles
        for (Point o : obstacles) g2.fillRoundRect(o.x * CELL + 1, o.y * CELL + 1, CELL - 2, CELL - 2, 6, 6);

        g2.setColor(new Color(0xFF5555));           // food
        g2.fillOval(food.x * CELL + 3, food.y * CELL + 3, CELL - 6, CELL - 6);

        boolean isHead = true;                      // snake
        for (Point p : snake) {
            g2.setColor(isHead ? new Color(0x9BFF9B) : new Color(0x3DBE5C));
            g2.fillRoundRect(p.x * CELL + 1, p.y * CELL + 1, CELL - 2, CELL - 2, 8, 8);
            isHead = false;
        }
        g2.translate(0, -HUD);

        if (gameOver) drawGameOver(g2);
        else if (paused) {
            overlay(g2);
            g2.setColor(Color.WHITE);
            g2.setFont(new Font("SansSerif", Font.BOLD, 40));
            centered(g2, "PAUSED", HEIGHT / 2);
        }
    }

    private void drawHud(Graphics2D g2) {
        g2.setColor(new Color(0x1E2130));
        g2.fillRect(0, 0, WIDTH, HUD);
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("SansSerif", Font.BOLD, 16));
        g2.drawString("Score: " + score, 14, 28);
        g2.drawString("Level: " + level, WIDTH / 2 - 30, 28);
        String best = "Best: " + (highScores.isEmpty() ? 0 : Math.max(highScores.get(0), score));
        g2.drawString(best, WIDTH - 14 - g2.getFontMetrics().stringWidth(best), 28);
    }

    private void drawGameOver(Graphics2D g2) {
        overlay(g2);
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("SansSerif", Font.BOLD, 44));
        centered(g2, "GAME OVER", 190);
        g2.setFont(new Font("SansSerif", Font.PLAIN, 20));
        centered(g2, "Score: " + score + "     Level: " + level, 230);
        g2.setFont(new Font("SansSerif", Font.BOLD, 20));
        centered(g2, "High scores", 290);
        g2.setFont(new Font("Monospaced", Font.PLAIN, 18));
        for (int i = 0; i < highScores.size(); i++) {
            centered(g2, (i + 1) + ".  " + highScores.get(i), 322 + i * 26);
        }
        g2.setFont(new Font("SansSerif", Font.PLAIN, 16));
        centered(g2, "Press ENTER to play again", HEIGHT - 50);
    }

    private void overlay(Graphics2D g2) {
        g2.setColor(new Color(0, 0, 0, 170));
        g2.fillRect(0, HUD, WIDTH, HEIGHT - HUD);
    }

    private void centered(Graphics2D g2, String text, int y) {
        g2.drawString(text, (WIDTH - g2.getFontMetrics().stringWidth(text)) / 2, y);
    }

    // ================= Input =================

    @Override
    public void keyPressed(KeyEvent e) {
        switch (e.getKeyCode()) {
            case KeyEvent.VK_UP:    case KeyEvent.VK_W: turn(0, -1); break;
            case KeyEvent.VK_DOWN:  case KeyEvent.VK_S: turn(0, 1);  break;
            case KeyEvent.VK_LEFT:  case KeyEvent.VK_A: turn(-1, 0); break;
            case KeyEvent.VK_RIGHT: case KeyEvent.VK_D: turn(1, 0);  break;
            case KeyEvent.VK_P:
                if (!gameOver) { paused = !paused; repaint(); }
                break;
            case KeyEvent.VK_ENTER: case KeyEvent.VK_SPACE:
                if (gameOver) newGame();
                break;
            default: break;
        }
    }

    /** Ignore a 180-degree reversal (it would make the snake hit itself). */
    private void turn(int ndx, int ndy) {
        if (ndx != -dx || ndy != -dy) { nextDx = ndx; nextDy = ndy; }
    }

    @Override public void keyReleased(KeyEvent e) { }
    @Override public void keyTyped(KeyEvent e) { }
}

/** Tiny synthesized sound effects (no audio files needed). Fails silently without a sound card. */
final class Sound {
    private Sound() { }

    static void eat()      { play(880, 80); }
    static void levelUp()  { play(1175, 250); }
    static void gameOver() { play(180, 450); }

    private static void play(int hz, int ms) {
        Thread t = new Thread(() -> {
            try {
                float rate = 22050f;
                AudioFormat fmt = new AudioFormat(rate, 8, 1, true, false);
                byte[] buf = new byte[(int) (rate * ms / 1000)];
                for (int i = 0; i < buf.length; i++) {
                    double fade = 1.0 - (double) i / buf.length;
                    buf[i] = (byte) (Math.sin(2 * Math.PI * hz * i / rate) * 60 * fade);
                }
                try (SourceDataLine line = AudioSystem.getSourceDataLine(fmt)) {
                    line.open(fmt);
                    line.start();
                    line.write(buf, 0, buf.length);
                    line.drain();
                }
            } catch (Exception ignored) { }
        });
        t.setDaemon(true);
        t.start();
    }
}