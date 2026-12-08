package com.deihs.mms.util;

import javafx.scene.image.Image;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;

/**
 * QR Code generator for DEIHS MMS asset tags and LAN portal links.
 * Delegates to the bundled Nayuki QR-Code-generator (MIT) for correct encoding.
 */
public final class QrCode {

    private QrCode() {}

    public static Image toFxImage(String text, int scale, int border) {
        com.deihs.mms.util.qrcodegen.QrCode qr = encodeInternal(text);
        int size = qr.size;
        int imgSize = (size + border * 2) * scale;
        WritableImage img = new WritableImage(imgSize, imgSize);
        PixelWriter pw = img.getPixelWriter();
        javafx.scene.paint.Color white = javafx.scene.paint.Color.WHITE;
        javafx.scene.paint.Color black = javafx.scene.paint.Color.web("#111827");
        for (int y = 0; y < imgSize; y++) {
            for (int x = 0; x < imgSize; x++) {
                pw.setColor(x, y, white);
            }
        }
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (qr.getModule(x, y)) {
                    int x0 = (x + border) * scale;
                    int y0 = (y + border) * scale;
                    for (int dy = 0; dy < scale; dy++) {
                        for (int dx = 0; dx < scale; dx++) {
                            pw.setColor(x0 + dx, y0 + dy, black);
                        }
                    }
                }
            }
        }
        return img;
    }

    /** Returns a boolean[row][col] matrix (true = dark). Kept for compatibility. */
    public static boolean[][] encode(String text) {
        com.deihs.mms.util.qrcodegen.QrCode qr = encodeInternal(text);
        boolean[][] out = new boolean[qr.size][qr.size];
        for (int y = 0; y < qr.size; y++) {
            for (int x = 0; x < qr.size; x++) {
                out[y][x] = qr.getModule(x, y);
            }
        }
        return out;
    }

    private static com.deihs.mms.util.qrcodegen.QrCode encodeInternal(String text) {
        String safe = text == null ? "" : text;
        return com.deihs.mms.util.qrcodegen.QrCode.encodeText(safe, com.deihs.mms.util.qrcodegen.QrCode.Ecc.MEDIUM);
    }
}
