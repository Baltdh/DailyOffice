package com.baltdh.dailyoffice;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Decodes, enhances and archives receipt photos in the app's private storage. */
final class ReceiptImages {
    private final Context context;

    ReceiptImages(Context context) { this.context = context; }

    /** Creates a grayscale, higher-contrast reading copy without modifying the source photo. */
    static Bitmap createScannedCopy(Bitmap source) {
        if (source == null || source.isRecycled()) throw new IllegalArgumentException("Foto original indisponível.");
        Bitmap scan = Bitmap.createBitmap(source.getWidth(), source.getHeight(), Bitmap.Config.RGB_565);
        Canvas canvas = new Canvas(scan);
        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        ColorMatrix grayscale = new ColorMatrix();
        grayscale.setSaturation(0f);
        ColorMatrix contrast = new ColorMatrix(new float[]{
                1.38f, 0f, 0f, 0f, -42f,
                0f, 1.38f, 0f, 0f, -42f,
                0f, 0f, 1.38f, 0f, -42f,
                0f, 0f, 0f, 1f, 0f
        });
        grayscale.postConcat(contrast);
        paint.setColorFilter(new ColorMatrixColorFilter(grayscale));
        canvas.drawBitmap(source, 0f, 0f, paint);
        paint.setColorFilter(null);
        return scan;
    }

    /** Decodes a downscaled copy to keep high-resolution phone photos from exhausting memory. */
    Bitmap decode(Uri uri, int maxDimension) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream stream = context.getContentResolver().openInputStream(uri)) {
            if (stream == null) throw new IOException("Imagem indisponível.");
            BitmapFactory.decodeStream(stream, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw new IOException("Formato de imagem inválido.");
        int sample = 1;
        while (Math.max(bounds.outWidth / sample, bounds.outHeight / sample) > maxDimension) sample *= 2;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        options.inPreferredConfig = Bitmap.Config.RGB_565;
        Bitmap bitmap;
        try (InputStream stream = context.getContentResolver().openInputStream(uri)) {
            if (stream == null) throw new IOException("Imagem indisponível.");
            bitmap = BitmapFactory.decodeStream(stream, null, options);
        }
        if (bitmap == null) throw new IOException("Falha ao decodificar imagem.");

        try (InputStream stream = context.getContentResolver().openInputStream(uri)) {
            if (stream != null) {
                android.media.ExifInterface exif = new android.media.ExifInterface(stream);
                int orientation = exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,
                        android.media.ExifInterface.ORIENTATION_NORMAL);
                float degrees = orientation == android.media.ExifInterface.ORIENTATION_ROTATE_90 ? 90f
                        : orientation == android.media.ExifInterface.ORIENTATION_ROTATE_180 ? 180f
                        : orientation == android.media.ExifInterface.ORIENTATION_ROTATE_270 ? 270f : 0f;
                if (degrees != 0f) {
                    Matrix matrix = new Matrix(); matrix.postRotate(degrees);
                    Bitmap rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
                    if (rotated != bitmap) bitmap.recycle();
                    bitmap = rotated;
                }
            }
        } catch (IOException | RuntimeException ignored) { /* Keep the decoded image even when EXIF metadata is malformed. */ }
        return bitmap;
    }

    /** Copies source bytes unchanged; this is the archival original, not the OCR preview. */
    File saveOriginal(Uri uri) throws IOException {
        File directory = new File(context.getFilesDir(), "receipts");
        if (!directory.exists() && !directory.mkdirs()) throw new IOException("Não foi possível criar a pasta de comprovantes.");
        File file = File.createTempFile("receipt_original_", ".original", directory);
        try (InputStream input = context.getContentResolver().openInputStream(uri);
             FileOutputStream output = new FileOutputStream(file)) {
            if (input == null) throw new IOException("Imagem original indisponível.");
            byte[] buffer = new byte[32 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            output.flush();
            if (file.length() == 0L) throw new IOException("A imagem original está vazia.");
            return file;
        } catch (IOException | RuntimeException ex) {
            file.delete();
            throw ex;
        }
    }

    /** Saves the grayscale/contrast-enhanced derivative separately from the untouched original. */
    File saveScanned(Bitmap scan) throws IOException {
        File directory = new File(context.getFilesDir(), "receipts");
        if (!directory.exists() && !directory.mkdirs()) throw new IOException("Não foi possível criar a pasta de comprovantes.");
        File file = File.createTempFile("receipt_scanned_", ".jpg", directory);
        try (FileOutputStream output = new FileOutputStream(file)) {
            if (!scan.compress(Bitmap.CompressFormat.JPEG, 94, output)) {
                throw new IOException("Não foi possível gravar a cópia digitalizada.");
            }
            return file;
        } catch (IOException | RuntimeException ex) {
            file.delete();
            throw ex;
        }
    }
}
