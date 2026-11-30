package giriatk.view;

import giriatk.util.Theme;

import javax.imageio.ImageIO;
import javax.swing.JWindow;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Layar pembuka (splash) saat aplikasi dimulai.
 *
 * Ditampilkan selama database disiapkan di background: logo/tulisan
 * muncul dengan animasi fade + scale, progress bar bergerak mengikuti
 * kesiapan database (bukan progress palsu yang dilepas begitu saja —
 * bar hanya penuh setelah database benar-benar siap dan waktu tampil
 * minimum lewat). Klik di splash melewati sisa animasi.
 */
public class SplashScreen extends JWindow {

    private static final int LEBAR = 460;
    private static final int TINGGI = 340;
    private static final long TAMPIL_MINIMUM_MS = 1500;
    private static final long FADE_IN_MS = 600;
    private static final long FADE_OUT_MS = 250;

    private final BufferedImage logo;
    private final Panel panel = new Panel();
    private final Timer timer;
    private final long waktuMulai = System.currentTimeMillis();

    private float animasi = 0f;
    private float progres = 0f;
    private volatile boolean dbSiap = false;
    private boolean lewati = false;
    private boolean fadeOut = false;
    private long fadeMulai = 0;
    private Runnable aksiSelesai;

    public SplashScreen() {
        this.logo = muatLogoSplash();
        setSize(LEBAR, TINGGI);
        setLocationRelativeTo(null);
        setContentPane(panel);
        try {
            setOpacity(0f);
        } catch (Exception ignored) {
            // Lingkungan yang tidak mendukung opacity per-window: splash
            // tetap tampil normal tanpa fade.
        }
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                lewati = true;
            }
        });
        timer = new Timer(16, e -> perTick());
        timer.start();
    }

    /** Dipanggil setelah persiapan database selesai (sukses atau gagal). */
    public void selesaikan(Runnable aksiSetelahSplash) {
        this.aksiSelesai = aksiSetelahSplash;
        this.dbSiap = true;
    }

    private void perTick() {
        long sekarang = System.currentTimeMillis();
        long elapsed = sekarang - waktuMulai;

        if (!fadeOut) {
            animasi = Math.min(1f, elapsed / (float) FADE_IN_MS);
            try {
                setOpacity(animasi);
            } catch (Exception ignored) {
            }
            float target = (dbSiap || lewati) ? 1f : Math.min(0.9f, elapsed / 2000f);
            progres += (target - progres) * 0.15f;
            if (target >= 1f && progres > 0.995f) {
                progres = 1f;
            }
            boolean waktuCukup = elapsed >= TAMPIL_MINIMUM_MS || lewati;
            if (dbSiap && waktuCukup && progres >= 1f) {
                fadeOut = true;
                fadeMulai = sekarang;
            }
        } else {
            float fo = (sekarang - fadeMulai) / (float) FADE_OUT_MS;
            try {
                setOpacity(Math.max(0f, 1f - fo));
            } catch (Exception ignored) {
            }
            if (fo >= 1f) {
                timer.stop();
                setVisible(false);
                dispose();
                if (aksiSelesai != null) {
                    aksiSelesai.run();
                }
                return;
            }
        }
        panel.repaint();
    }

    private static float easeOut(float t) {
        return 1f - (1f - t) * (1f - t) * (1f - t);
    }

    /**
     * Cari logo dari file saja (tanpa menyentuh database — splash tampil
     * sebelum database siap). Urutan: folder kerja, lalu naik dari lokasi
     * jar/classes. Bila tidak ada, splash memakai monogram teks.
     */
    private static BufferedImage muatLogoSplash() {
        String[] kandidat = {
            "images/logo-giriatk-warna.png", "images/logo.png", "images/logo-toko.png",
            "logo-giriatk-warna.png", "logo.png"
        };
        for (String k : kandidat) {
            BufferedImage img = cobaMuat(new File(k));
            if (img != null) {
                return img;
            }
        }
        try {
            File basis = new File(SplashScreen.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            File dir = basis.isFile() ? basis.getParentFile() : basis;
            for (int i = 0; i < 3 && dir != null; i++) {
                for (String k : kandidat) {
                    BufferedImage img = cobaMuat(new File(dir, k));
                    if (img != null) {
                        return img;
                    }
                }
                dir = dir.getParentFile();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static BufferedImage cobaMuat(File f) {
        if (f == null || !f.exists()) {
            return null;
        }
        try {
            return ImageIO.read(f);
        } catch (Exception ex) {
            return null;
        }
    }

    private class Panel extends javax.swing.JPanel {

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();

            g2.setColor(Theme.CANVAS);
            g2.fillRect(0, 0, w, h);

            float a = easeOut(animasi);
            int geserY = (int) ((1f - a) * 12);
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, a))));

            int cx = w / 2;
            int zonaLogoTengahY = 104 + geserY;

            if (logo != null) {
                double skala = 0.85 + 0.15 * a;
                int lw = (int) (170 * skala);
                int lh = (int) (logo.getHeight() * (lw / (double) logo.getWidth()));
                if (lh > 110) {
                    lw = (int) (lw * (110.0 / lh));
                    lh = 110;
                }
                g2.drawImage(logo, cx - lw / 2, zonaLogoTengahY - lh / 2, lw, lh, null);
            } else {
                int sisi = (int) (76 * (0.85 + 0.15 * a));
                g2.setColor(Theme.ACCENT);
                g2.fillRect(cx - sisi / 2, zonaLogoTengahY - sisi / 2, sisi, sisi);
                g2.setColor(Theme.SURFACE);
                g2.setFont(Theme.display(Font.BOLD, 40));
                gambarTeksTengah(g2, "G", cx, zonaLogoTengahY);
            }

            g2.setColor(Theme.INK);
            g2.setFont(Theme.display(Font.BOLD, 25));
            gambarTeksTengah(g2, "GiriATK & Print", cx, 198 + geserY);

            g2.setColor(Theme.MUTED);
            g2.setFont(Theme.text(Font.PLAIN, 12));
            gambarTeksTengah(g2, "Sistem Kasir Toko & Jasa Cetak", cx, 222 + geserY);

            g2.setColor(Theme.MUTED);
            g2.setFont(Theme.text(Font.PLAIN, 11));
            gambarTeksTengah(g2, dbSiap ? "Siap digunakan" : "Menyiapkan aplikasi & database...", cx, 264);

            int lebarBar = 260;
            int barX = cx - lebarBar / 2;
            int barY = 278;
            g2.setColor(Theme.SURFACE_MUTED);
            g2.fillRect(barX, barY, lebarBar, 5);
            g2.setColor(Theme.ACCENT);
            g2.fillRect(barX, barY, (int) (lebarBar * Math.max(0f, Math.min(1f, progres))), 5);

            g2.setColor(Theme.FAINT);
            g2.setFont(Theme.text(Font.PLAIN, 10));
            gambarTeksTengah(g2, "Giri ATK - Watugilang, Lumbang, Pasuruan", cx, 314);

            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1f));
            g2.setColor(Theme.INK);
            g2.drawRect(1, 1, w - 3, h - 3);
            g2.drawRect(2, 2, w - 5, h - 5);
            g2.dispose();
        }

        private void gambarTeksTengah(Graphics2D g2, String teks, int cx, int yTengah) {
            FontMetrics fm = g2.getFontMetrics();
            int x = cx - fm.stringWidth(teks) / 2;
            int y = yTengah + (fm.getAscent() - fm.getDescent()) / 2;
            g2.drawString(teks, x, y);
        }
    }
}
