package mission2160;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.microedition.lcdui.*;
import javax.microedition.midlet.MIDlet;
import javax.microedition.rms.*;

/**
 * MISSION 2160 - jeu d'arcade vue de dessus pour Java ME (128x160).
 *
 * Commandes :
 *   Pavé directionnel : deplacer le vaisseau
 *   OK / touche 5 / #  : tirer
 *   *                 : pause / retour
 */
public class GameCanvas extends Canvas implements Runnable {

    // Etats
    private static final int MENU = 0;
    private static final int PLAY = 1;
    private static final int PAUSE = 2;
    private static final int OVER = 3;
    private static final int HELP = 4;

    // Zones de jeu
    private static final int FW = 128;
    private static final int FH = 160;
    private static final int FIELD_TOP = 12;

    // Entree (bits)
    private static final int K_UP = 1, K_DOWN = 2, K_LEFT = 4, K_RIGHT = 8, K_FIRE = 16;

    // Limites entites
    private static final int MAX_ENEMY = 10;
    private static final int MAX_SHOT = 8;   // balles joueur
    private static final int MAX_ESHOT = 10; // balles ennemies
    private static final int MAX_PART = 24;
    private static final int MAX_BONUS = 2;

    private final MIDlet midlet;
    private final Image buf;
    private final Graphics bg;
    private final Font font;
    private final Font fontBig;

    // Sprites
    private final Image imgShip, imgShipHit, imgDrone, imgDroneFast;
    private final Image imgBullet, imgEShot, imgBlock, imgBonus;

    private Thread thread;
    private volatile boolean running;
    private volatile boolean paused;

    private int state = MENU;
    private int menuSel = 0;
    private int keys;
    private int fireCd;

    // Partie
    private int score, highScore, lives, level, killsNeeded, kills;
    private int invincible;
    private int spawnTimer, bonusTimer;
    private int shake;

    // Joueur
    private int px, py, pvx, pvy;
    private int dirX = 0, dirY = -1;

    // Entites (tableaux fixes)
    private final int[] ex = new int[MAX_ENEMY];
    private final int[] ey = new int[MAX_ENEMY];
    private final int[] evx = new int[MAX_ENEMY];
    private final int[] evy = new int[MAX_ENEMY];
    private final int[] etype = new int[MAX_ENEMY]; // 0=normal 1=rapide
    private final int[] efire = new int[MAX_ENEMY];
    private final int[] ephase = new int[MAX_ENEMY];
    private int enemyCount;

    private final int[] bx = new int[MAX_SHOT];
    private final int[] by = new int[MAX_SHOT];
    private final int[] bvx = new int[MAX_SHOT];
    private final int[] bvy = new int[MAX_SHOT];
    private final int[] balive = new int[MAX_SHOT];
    private int bulletCount;

    private final int[] sx = new int[MAX_ESHOT];
    private final int[] sy = new int[MAX_ESHOT];
    private final int[] svx = new int[MAX_ESHOT];
    private final int[] svy = new int[MAX_ESHOT];
    private final int[] salive = new int[MAX_ESHOT];
    private int eshotCount;

    private final int[] gx = new int[MAX_PART];
    private final int[] gy = new int[MAX_PART];
    private final int[] gvx = new int[MAX_PART];
    private final int[] gvy = new int[MAX_PART];
    private final int[] glife = new int[MAX_PART];
    private final int[] gcol = new int[MAX_PART];
    private int partCount;

    private final int[] nx = new int[MAX_BONUS];
    private final int[] ny = new int[MAX_BONUS];
    private final int[] nalive = new int[MAX_BONUS];
    private int bonusCount;

    // Murs du niveau courant : x,y,w,h par bloc (index*4)
    private int[] walls;
    private int wallCount;

    // RecordStore
    private static final String RS_NAME = "mission2160";

    // Layouts de niveaux : x,y,w,h,...
    private static final int[][] LEVELS = {
        { 30, 60, 16, 16,  82, 60, 16, 16,  56, 90, 16, 16 },
        { 20, 50, 14, 14,  94, 50, 14, 14,  40, 95, 14, 14,  74, 95, 14, 14,  57, 130, 14, 14 },
        { 16, 45, 14, 14,  98, 45, 14, 14,  30, 80, 14, 14,  84, 80, 14, 14,  57, 115, 14, 14 },
        { 24, 40, 16, 16,  88, 40, 16, 16,  16, 75, 14, 14,  98, 75, 14, 14,  40, 110, 14, 14,  74, 110, 14, 14 }
    };

    public GameCanvas(MIDlet m) {
        midlet = m;
        setFullScreenMode(true);
        buf = Image.createImage(FW, FH);
        bg = buf.getGraphics();
        font = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL);
        fontBig = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM);

        imgShip = Sprites.makeImage(Sprites.SHIP);
        imgShipHit = Sprites.makeImage(Sprites.SHIP_HIT);
        imgDrone = Sprites.makeImage(Sprites.DRONE);
        imgDroneFast = Sprites.makeImage(Sprites.DRONE_FAST);
        imgBullet = Sprites.makeImage(Sprites.BULLET);
        imgEShot = Sprites.makeImage(Sprites.ESHOT);
        imgBlock = Sprites.makeImage(Sprites.BLOCK);
        imgBonus = Sprites.makeImage(Sprites.BONUS);

        highScore = loadHighScore();
        walls = new int[64];
    }

    // ---------------- Cycle de vie ----------------

    public void start() {
        running = true;
        paused = false;
        thread = new Thread(this);
        thread.start();
    }

    public void pause() {
        paused = true;
    }

    public void resume() {
        paused = false;
    }

    public void stop() {
        running = false;
        saveHighScore();
        if (thread != null) {
            try { thread.join(500); } catch (InterruptedException e) {}
        }
    }

    public void run() {
        long last = System.currentTimeMillis();
        while (running) {
            long now = System.currentTimeMillis();
            long dt = now - last;
            last = now;
            if (dt > 120) dt = 120;
            // ~15 ticks/seconde
            if (dt >= 66) {
                if (!paused) update();
                repaint();
                serviceRepaints();
                last = now;
            } else {
                try { Thread.sleep(66 - dt); } catch (InterruptedException e) {}
            }
        }
    }

    // ---------------- Entree ----------------

    protected void keyPressed(int keyCode) {
        int a = getGameAction(keyCode);
        if (keyCode == Canvas.KEY_STAR || a == Canvas.GAME_B) {
            pauseRequested = true;
            return;
        }
        int bit = 0;
        if (a == Canvas.UP) bit |= K_UP;
        if (a == Canvas.DOWN) bit |= K_DOWN;
        if (a == Canvas.LEFT) bit |= K_LEFT;
        if (a == Canvas.RIGHT) bit |= K_RIGHT;
        if (a == Canvas.FIRE || a == Canvas.GAME_A ||
            keyCode == Canvas.KEY_NUM5 || keyCode == Canvas.KEY_POUND) bit |= K_FIRE;
        keys |= bit;
    }

    protected void keyReleased(int keyCode) {
        int a = getGameAction(keyCode);
        if (keyCode == Canvas.KEY_STAR || a == Canvas.GAME_B) return;
        int bit = 0;
        if (a == Canvas.UP) bit |= K_UP;
        if (a == Canvas.DOWN) bit |= K_DOWN;
        if (a == Canvas.LEFT) bit |= K_LEFT;
        if (a == Canvas.RIGHT) bit |= K_RIGHT;
        if (a == Canvas.FIRE || a == Canvas.GAME_A ||
            keyCode == Canvas.KEY_NUM5 || keyCode == Canvas.KEY_POUND) bit |= K_FIRE;
        keys &= ~bit;
    }

    private boolean pressed(int bit) {
        return (keys & bit) != 0;
    }

    private void consumeFire() {
        keys &= ~K_FIRE;
    }

    // ---------------- Logique ----------------

    private void update() {
        if (shake > 0) shake--;
        if (invincible > 0) invincible--;
        if (fireCd > 0) fireCd--;
        if (overTimer > 0) overTimer--;

        // Touche pause (*) : bascule PLAY<->PAUSE, sort de l'aide
        if (pauseRequested) {
            pauseRequested = false;
            if (state == PLAY) { state = PAUSE; keys = 0; return; }
            if (state == PAUSE) { state = PLAY; keys = 0; return; }
            if (state == HELP) { state = MENU; keys = 0; return; }
        }

        switch (state) {
            case MENU: updateMenu(); break;
            case PLAY: updatePlay(); break;
            case PAUSE:
                if ((keys & K_FIRE) != 0) { state = PLAY; keys = 0; }
                break;
            case OVER:
                if (overTimer <= 0 && pressed(K_FIRE)) { newGame(); state = PLAY; }
                break;
            case HELP:
                if ((keys & K_FIRE) != 0) { state = MENU; keys = 0; }
                break;
        }
    }

    private void updateMenu() {
        int nav = 0;
        if (pressed(K_UP)) nav = -1;
        if (pressed(K_DOWN)) nav = 1;
        if (nav != 0) {
            menuSel = (menuSel + nav + 2) % 2;
            // evite le repeat : on consomme les directions
            keys &= ~(K_UP | K_DOWN);
        }
        if (pressed(K_FIRE)) {
            consumeFire();
            if (menuSel == 0) { newGame(); state = PLAY; }
            else { state = HELP; }
        }
    }

    private void resumePlay() {
        state = PLAY;
        keys = 0;
    }

    private void newGame() {
        score = 0; lives = 3; level = 1; kills = 0;
        killsNeeded = 5 + level * 3;
        px = FW / 2; py = FH - 30;
        pvx = pvy = 0; dirX = 0; dirY = -1;
        invincible = 0; fireCd = 0; spawnTimer = 30; bonusTimer = 200;
        overTimer = 0;
        enemyCount = 0; bulletCount = 0; eshotCount = 0; partCount = 0; bonusCount = 0;
        loadLevel(level);
    }

    private void loadLevel(int lv) {
        wallCount = 0;
        int[] layout = LEVELS[(lv - 1) % LEVELS.length];
        for (int i = 0; i + 3 < layout.length && wallCount < 15; i += 4) {
            walls[wallCount * 4] = layout[i];
            walls[wallCount * 4 + 1] = layout[i + 1];
            walls[wallCount * 4 + 2] = layout[i + 2];
            walls[wallCount * 4 + 3] = layout[i + 3];
            wallCount++;
        }
    }

    private void nextLevel() {
        level++;
        kills = 0;
        killsNeeded = 5 + level * 3;
        // vide les ennemis restants, petit repos
        enemyCount = 0; eshotCount = 0;
        spawnTimer = 20;
        loadLevel(level);
    }

    private void updatePlay() {
        // --- Deplacement joueur ---
        int spd = 2;
        pvx = 0; pvy = 0;
        if (pressed(K_LEFT)) { pvx = -spd; dirX = -1; dirY = 0; }
        if (pressed(K_RIGHT)) { pvx = spd; dirX = 1; dirY = 0; }
        if (pressed(K_UP)) { pvy = -spd; dirX = 0; dirY = -1; }
        if (pressed(K_DOWN)) { pvy = spd; dirX = 0; dirY = 1; }
        px += pvx; py += pvy;
        clampPlayer();

        // --- Tir joueur ---
        if (pressed(K_FIRE) && fireCd <= 0 && bulletCount < MAX_SHOT) {
            fireCd = 18;
            bx[bulletCount] = px; by[bulletCount] = py - 8;
            bvx[bulletCount] = dirX * 5; bvy[bulletCount] = dirY * 5;
            balive[bulletCount] = 1;
            bulletCount++;
        }

        updateBullets();
        updateEnemies();
        updateEShots();
        updateParticles();
        updateBonus();
        collide();

        // Apparition ennemis
        spawnTimer--;
        int maxEnemies = Math.min(3 + level, 7);
        if (spawnTimer <= 0 && enemyCount < maxEnemies) {
            spawnEnemy();
            int base = 90 - level * 8;
            if (base < 35) base = 35;
            spawnTimer = base;
        }
        if (kills >= killsNeeded) {
            score += 50 + level * 10;
            nextLevel();
        }
    }

    private volatile boolean pauseRequested;
    private int overTimer;

    private void clampPlayer() {
        if (px < 8) px = 8;
        if (px > FW - 8) px = FW - 8;
        if (py < FIELD_TOP + 8) py = FIELD_TOP + 8;
        if (py > FH - 8) py = FH - 8;
        // murs
        for (int i = 0; i < wallCount; i++) {
            int wx = walls[i * 4], wy = walls[i * 4 + 1];
            int ww = walls[i * 4 + 2], wh = walls[i * 4 + 3];
            if (px + 4 > wx && px - 4 < wx + ww && py + 4 > wy && py - 4 < wy + wh) {
                // poussee simple vers l'exterieur
                if (pvx > 0) px = wx - 4; else if (pvx < 0) px = wx + ww + 4;
                else if (pvy > 0) py = wy - 4; else if (pvy < 0) py = wy + wh + 4;
            }
        }
    }

    private void updateBullets() {
        for (int i = 0; i < bulletCount; i++) {
            if (balive[i] == 0) continue;
            bx[i] += bvx[i]; by[i] += bvy[i];
            if (bx[i] < 0 || bx[i] >= FW || by[i] < FIELD_TOP || by[i] >= FH) {
                balive[i] = 0;
            }
        }
        // compactage occasionnel
        if (bulletCount >= MAX_SHOT) {
            int w = 0;
            for (int i = 0; i < bulletCount; i++) {
                if (balive[i] != 0) {
                    bx[w] = bx[i]; by[w] = by[i]; bvx[w] = bvx[i]; bvy[w] = bvy[i]; balive[w] = balive[i];
                    w++;
                }
            }
            bulletCount = w;
        }
    }

    private void spawnEnemy() {
        if (enemyCount >= MAX_ENEMY) return;
        // apparition sur les cotes, jamais dans un mur
        int side = (int) (Math.random() * 4);
        int x = 0, y = 0, tries = 0;
        boolean ok = false;
        while (!ok && tries++ < 20) {
            if (side == 0) { x = 10 + (int) (Math.random() * (FW - 20)); y = FIELD_TOP + 6; }
            else if (side == 1) { x = 10 + (int) (Math.random() * (FW - 20)); y = FH - 12; }
            else if (side == 2) { x = 6; y = FIELD_TOP + 10 + (int) (Math.random() * (FH - FIELD_TOP - 20)); }
            else { x = FW - 6; y = FIELD_TOP + 10 + (int) (Math.random() * (FH - FIELD_TOP - 20)); }
            ok = !pointInWall(x, y);
        }
        boolean fast = level >= 2 && Math.random() < 0.35;
        ex[enemyCount] = x; ey[enemyCount] = y;
        evx[enemyCount] = 0; evy[enemyCount] = 0;
        etype[enemyCount] = fast ? 1 : 0;
        efire[enemyCount] = 0;
        ephase[enemyCount] = (int) (Math.random() * 100);
        enemyCount++;
    }

    private boolean pointInWall(int x, int y) {
        for (int i = 0; i < wallCount; i++) {
            if (x > walls[i * 4] && x < walls[i * 4] + walls[i * 4 + 2] &&
                y > walls[i * 4 + 1] && y < walls[i * 4 + 1] + walls[i * 4 + 3]) return true;
        }
        return false;
    }

    private void updateEnemies() {
        for (int i = 0; i < enemyCount; i++) {
            int spd = etype[i] == 1 ? 2 : (1 + level / 3);
            ephase[i] += 1;
            int dx = px - ex[i], dy = py - ey[i];
            int dist = (int) Math.sqrt(dx * dx + dy * dy);
            int mx = 0, my = 0;
            if (dist > 1) {
                mx = (int) ((long) dx * spd * 10 / dist);
                my = (int) ((long) dy * spd * 10 / dist);
            }
            // wobble perpendiculaire
            int wob = (ephase[i] % 40 < 20 ? 1 : -1);
            int nx2 = -(my / 10), ny2 = mx / 10;
            mx += nx2 * wob; my += ny2 * wob;
            ex[i] += mx / 10; ey[i] += my / 10;
            if (ex[i] < 6) ex[i] = 6; if (ex[i] > FW - 6) ex[i] = FW - 6;
            if (ey[i] < FIELD_TOP + 6) ey[i] = FIELD_TOP + 6; if (ey[i] > FH - 6) ey[i] = FH - 6;
            // un mur bloque : recule
            if (pointInWall(ex[i], ey[i])) { ex[i] -= mx / 10; ey[i] -= my / 10; }

            // Tir ennemi (drones normaux seulement, a distance moyenne)
            if (etype[i] == 0 && dist < 70 && dist > 20 && efire[i] <= 0 &&
                eshotCount < MAX_ESHOT && Math.random() < 0.06) {
                efire[i] = 90;
                sx[eshotCount] = ex[i]; sy[eshotCount] = ey[i];
                svx[eshotCount] = (int) ((long) dx * 16 / (dist * 10));
                svy[eshotCount] = (int) ((long) dy * 16 / (dist * 10));
                salive[eshotCount] = 1;
                eshotCount++;
            }
            if (efire[i] > 0) efire[i]--;
        }
        // compactage
        int w = 0;
        for (int i = 0; i < enemyCount; i++) {
            if (ex[i] >= 0) {
                ex[w] = ex[i]; ey[w] = ey[i]; evx[w] = evx[i]; evy[w] = evy[i];
                etype[w] = etype[i]; efire[w] = efire[i]; ephase[w] = ephase[i];
                w++;
            }
        }
        enemyCount = w;
    }

    private void updateEShots() {
        for (int i = 0; i < eshotCount; i++) {
            if (salive[i] == 0) continue;
            sx[i] += svx[i]; sy[i] += svy[i];
            if (sx[i] < 0 || sx[i] >= FW || sy[i] < FIELD_TOP || sy[i] >= FH ||
                pointInWall(sx[i], sy[i])) salive[i] = 0;
        }
        int w = 0;
        for (int i = 0; i < eshotCount; i++) {
            if (salive[i] != 0) {
                sx[w] = sx[i]; sy[w] = sy[i]; svx[w] = svx[i]; svy[w] = svy[i]; salive[w] = salive[i]; w++;
            }
        }
        eshotCount = w;
    }

    private void updateBonus() {
        bonusTimer--;
        if (bonusTimer <= 0 && bonusCount < MAX_BONUS) {
            int x = 12 + (int) (Math.random() * (FW - 24));
            int y = FIELD_TOP + 10 + (int) (Math.random() * (FH - FIELD_TOP - 30));
            if (!pointInWall(x, y)) {
                nx[bonusCount] = x; ny[bonusCount] = y; nalive[bonusCount] = 1; bonusCount++;
            }
            bonusTimer = 350;
        }
        for (int i = 0; i < bonusCount; i++) {
            if (nalive[i] != 0 && Math.abs(px - nx[i]) < 9 && Math.abs(py - ny[i]) < 9) {
                nalive[i] = 0; score += 25; shake = 3;
            }
        }
    }

    private void spawnParticles(int x, int y, int n) {
        for (int i = 0; i < n && partCount < MAX_PART; i++) {
            gx[partCount] = x; gy[partCount] = y;
            gvx[partCount] = (int) (Math.random() * 5) - 2;
            gvy[partCount] = (int) (Math.random() * 5) - 2;
            glife[partCount] = 20 + (int) (Math.random() * 15);
            gcol[partCount] = (Math.random() < 0.5) ? 0xFFFF6020 : 0xFFFFC020;
            partCount++;
        }
    }

    private void updateParticles() {
        int w = 0;
        for (int i = 0; i < partCount; i++) {
            if (glife[i] > 0) {
                gx[i] += gvx[i]; gy[i] += gvy[i]; glife[i]--;
                gx[w] = gx[i]; gy[w] = gy[i]; gvx[w] = gvx[i]; gvy[w] = gvy[i];
                glife[w] = glife[i]; gcol[w] = gcol[i]; w++;
            }
        }
        partCount = w;
    }

    private void collide() {
        // balles joueur vs ennemis
        for (int i = 0; i < bulletCount; i++) {
            if (balive[i] == 0) continue;
            for (int j = 0; j < enemyCount; j++) {
                if (ex[j] < 0) continue;
                if (Math.abs(bx[i] - ex[j]) < 7 && Math.abs(by[i] - ey[j]) < 7) {
                    balive[i] = 0;
                    spawnParticles(ex[j], ey[j], 8);
                    ex[j] = -1000; // marque pour suppression
                    kills++;
                    score += 10;
                    shake = 4;
                    break;
                }
            }
        }
        // balles joueur vs murs : les balles s'arretent sur les blocs
        for (int i = 0; i < bulletCount; i++) {
            if (balive[i] != 0 && pointInWall(bx[i], by[i])) balive[i] = 0;
        }
        // ennemis vs joueur
        if (invincible <= 0) {
            for (int j = 0; j < enemyCount; j++) {
                if (ex[j] < 0 || ex[j] < -500) continue;
                if (Math.abs(px - ex[j]) < 10 && Math.abs(py - ey[j]) < 10) {
                    hitPlayer();
                    ex[j] = -2000 - j; // detruit
                    break;
                }
            }
            // tirs ennemis vs joueur
            if (invincible <= 0) {
                for (int i = 0; i < eshotCount; i++) {
                    if (salive[i] != 0 && Math.abs(px - sx[i]) < 8 && Math.abs(py - sy[i]) < 8) {
                        salive[i] = 0;
                        hitPlayer();
                        break;
                    }
                }
            }
        }
        // compactage ennemis (suppression)
        int w = 0;
        for (int i = 0; i < enemyCount; i++) {
            if (ex[i] > -999) {
                ex[w] = ex[i]; ey[w] = ey[i]; evx[w] = evx[i]; evy[w] = evy[i];
                etype[w] = etype[i]; efire[w] = efire[i]; ephase[w] = ephase[i];
                w++;
            }
        }
        enemyCount = w;
    }

    private void hitPlayer() {
        lives--;
        invincible = 150;
        spawnParticles(px, py, 10);
        shake = 6;
        if (lives <= 0) {
            if (score > highScore) {
                highScore = score;
                saveHighScore();
            }
            state = OVER;
            keys = 0;
            overTimer = 45;
        } else {
            // respawn centre-bas
            px = FW / 2; py = FH - 30;
        }
    }

    // ---------------- Rendu ----------------

    protected void paint(Graphics g) {
        render(bg);
        if (shake > 0) {
            g.drawImage(buf, (Math.random() < 0.5 ? -1 : 1), (Math.random() < 0.5 ? -1 : 1), 0);
        } else {
            g.drawImage(buf, 0, 0, 0);
        }
    }

    private void render(Graphics g) {
        g.setColor(0xFF0A0A1E);
        g.fillRect(0, 0, FW, FH);

        switch (state) {
            case MENU: renderMenu(g); break;
            case PLAY: renderPlay(g); break;
            case PAUSE: renderPlay(g); renderPause(g); break;
            case OVER: renderPlay(g); renderOver(g); break;
            case HELP: renderHelp(g); break;
        }
    }

    private void renderMenu(Graphics g) {
        g.setColor(0xFFFFFFFF);
        g.setFont(fontBig);
        String t = "MISSION";
        g.drawString(t, (FW - fontBig.stringWidth(t)) / 2, 30, 0);
        t = "2160";
        g.setColor(0xFFFFFF20);
        g.drawString(t, (FW - fontBig.stringWidth(t)) / 2, 48, 0);

        g.setFont(font);
        g.setColor(0xFF20FFFF);
        g.drawString("HI " + highScore, (FW - font.stringWidth("HI " + highScore)) / 2, 70, 0);

        g.setColor(menuSel == 0 ? 0xFFFFFFFF : 0xFF808080);
        g.drawString("> JOUER", 40, 95, 0);
        g.setColor(menuSel == 1 ? 0xFFFFFFFF : 0xFF808080);
        g.drawString("> AIDE", 40, 112, 0);

        g.setColor(0xFF606060);
        g.drawString("* = pause", 44, 140, 0);
    }

    private void renderHelp(Graphics g) {
        g.setColor(0xFFFFFFFF);
        g.setFont(fontBig);
        String t = "AIDE";
        g.drawString(t, (FW - fontBig.stringWidth(t)) / 2, 30, 0);
        g.setFont(font);
        g.setColor(0xFFFFFFFF);
        g.drawString("Croix : deplacer", 12, 60, 0);
        g.drawString("OK/5/# : tirer", 12, 76, 0);
        g.drawString("* : pause", 12, 92, 0);
        g.drawString("Detruisez les drones", 12, 116, 0);
        g.drawString("Evitez les tirs rouges", 12, 130, 0);
        g.drawString("(*) retour", 12, 148, 0);
    }

    private void renderPlay(Graphics g) {
        // HUD
        g.setFont(font);
        g.setColor(0xFF000000);
        g.fillRect(0, 0, FW, FIELD_TOP - 1);
        g.setColor(0xFF20FFFF);
        g.drawString("SC" + score, 4, 2, 0);
        g.setColor(0xFFFFFFFF);
        g.drawString("N" + level, 52, 2, 0);
        g.setColor(0xFFFF6020);
        g.drawString("HI" + highScore, 88, 2, 0);
        // vies
        for (int i = 0; i < lives; i++) {
            g.drawImage(imgShip, FW - 14 - i * 13, 1, 0);
        }

        // murs
        g.setColor(0xFF000000);
        for (int i = 0; i < wallCount; i++) {
            drawTiled(g, imgBlock, walls[i * 4], walls[i * 4 + 1], walls[i * 4 + 2], walls[i * 4 + 3]);
        }
        // bordures
        g.setColor(0xFF3050A0);
        g.fillRect(0, FIELD_TOP - 1, FW, 2);
        g.fillRect(0, FH - 2, FW, 2);
        g.fillRect(0, FIELD_TOP - 1, 2, FH - FIELD_TOP + 1);
        g.fillRect(FW - 2, FIELD_TOP - 1, 2, FH - FIELD_TOP + 1);

        // bonus
        for (int i = 0; i < bonusCount; i++) {
            if (nalive[i] != 0) g.drawImage(imgBonus, nx[i] - 3, ny[i] - 3, 0);
        }

        // ennemis
        for (int i = 0; i < enemyCount; i++) {
            if (ex[i] < 0) continue;
            g.drawImage(etype[i] == 1 ? imgDroneFast : imgDrone, ex[i] - 4, ey[i] - 4, 0);
        }

        // balles
        for (int i = 0; i < bulletCount; i++) {
            if (balive[i] != 0) g.drawImage(imgBullet, bx[i] - 2, by[i] - 2, 0);
        }
        for (int i = 0; i < eshotCount; i++) {
            if (salive[i] != 0) g.drawImage(imgEShot, sx[i] - 2, sy[i] - 1, 0);
        }

        // joueur (clignote en invincibilite)
        if (invincible <= 0 || (invincible % 8) < 5) {
            g.drawImage(imgShip, px - 5, py - 5, 0);
        } else {
            g.drawImage(imgShipHit, px - 5, py - 5, 0);
        }

        // particules
        for (int i = 0; i < partCount; i++) {
            g.setColor(gcol[i]);
            g.fillRect(gx[i], gy[i], 2, 2);
        }
    }

    private void drawTiled(Graphics g, Image tile, int x, int y, int w, int h) {
        int tw = tile.getWidth(), th = tile.getHeight();
        for (int ty = y; ty < y + h; ty += th) {
            for (int tx = x; tx < x + w; tx += tw) {
                g.drawImage(tile, tx, ty, 0);
            }
        }
    }

    private void renderPause(Graphics g) {
        g.setColor(0x80000000);
        g.fillRect(0, 0, FW, FH);
        g.setFont(fontBig);
        g.setColor(0xFFFFFFFF);
        String t = "PAUSE";
        g.drawString(t, (FW - fontBig.stringWidth(t)) / 2, 70, 0);
        g.setFont(font);
        t = "OK/5 pour reprendre";
        g.drawString(t, (FW - font.stringWidth(t)) / 2, 95, 0);
    }

    private void renderOver(Graphics g) {
        g.setColor(0xA0000000);
        g.fillRect(0, 0, FW, FH);
        g.setFont(fontBig);
        g.setColor(0xFFFF4020);
        String t = "GAME OVER";
        g.drawString(t, (FW - fontBig.stringWidth(t)) / 2, 50, 0);
        g.setFont(font);
        g.setColor(0xFFFFFFFF);
        t = "SCORE " + score;
        g.drawString(t, (FW - font.stringWidth(t)) / 2, 80, 0);
        if (score >= highScore && score > 0) {
            g.setColor(0xFFFFFF20);
            t = "NOUVEAU RECORD !";
            g.drawString(t, (FW - font.stringWidth(t)) / 2, 95, 0);
        }
        t = "OK = rejouer";
        g.setColor(0xFF20FFFF);
        g.drawString(t, (FW - font.stringWidth(t)) / 2, 125, 0);
    }

    // ---------------- RecordStore ----------------

    private int loadHighScore() {
        RecordStore rs = null;
        try {
            rs = RecordStore.openRecordStore(RS_NAME, true);
            if (rs.getNumRecords() > 0) {
                RecordEnumeration re = rs.enumerateRecords(null, null, false);
                if (re.hasNextElement()) {
                    byte[] data = re.nextRecord();
                    if (data.length >= 4) {
                        return ((data[0] & 0xFF) << 24) | ((data[1] & 0xFF) << 16) |
                               ((data[2] & 0xFF) << 8) | (data[3] & 0xFF);
                    }
                }
            }
        } catch (Exception e) {
            // pas grave : record par defaut
        } finally {
            try { if (rs != null) rs.closeRecordStore(); } catch (Exception e) {}
        }
        return 0;
    }

    private void saveHighScore() {
        RecordStore rs = null;
        try {
            rs = RecordStore.openRecordStore(RS_NAME, true);
            ByteArrayOutputStream bos = new ByteArrayOutputStream(4);
            bos.write((highScore >> 24) & 0xFF);
            bos.write((highScore >> 16) & 0xFF);
            bos.write((highScore >> 8) & 0xFF);
            bos.write(highScore & 0xFF);
            byte[] data = bos.toByteArray();
            if (rs.getNumRecords() == 0) {
                rs.addRecord(data, 0, data.length);
            } else {
                RecordEnumeration re = rs.enumerateRecords(null, null, false);
                int id = re.nextRecordId();
                rs.setRecord(id, data, 0, data.length);
            }
        } catch (Exception e) {
            // echec silencieux : le record n'est pas critique
        } finally {
            try { if (rs != null) rs.closeRecordStore(); } catch (Exception e) {}
        }
    }
}
