package com.wesbos.framecalendar;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.text.TextPaint;
import android.text.TextUtils;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Renders the 3- or 6-month planner as an A4 PDF (landscape for six months). */
final class CalendarPdf {
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yyyy", Locale.UK);
    private static final String[] WEEKDAYS = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
    private static final int A4_SHORT = 595, A4_LONG = 842, MARGIN = 12;
    private static final int GRID_TOP = 36, GUTTER = 23, DAY_NUMBER = 16, CELL_END_PAD = 3;

    private final PrintCalendar calendar;
    final String title;
    private final int pageWidth, pageHeight, width;
    private final float columnWidth, rowHeight;

    CalendarPdf(PrintCalendar calendar) {
        this.calendar = calendar;
        title = calendar.first.format(MONTH) + " - " + calendar.last.format(MONTH);
        boolean landscape = calendar.months > 3;
        pageWidth = landscape ? A4_LONG : A4_SHORT;
        pageHeight = landscape ? A4_SHORT : A4_LONG;
        width = pageWidth - 2 * MARGIN;
        columnWidth = (width - 2f * GUTTER) / calendar.months;
        rowHeight = (pageHeight - 2f * MARGIN - GRID_TOP) / calendar.rows;
    }

    String fileName() {
        return "Calendar " + title + ".pdf";
    }

    byte[] render() throws IOException {
        PdfDocument document = new PdfDocument();
        try {
            Rect content = new Rect(MARGIN, MARGIN, pageWidth - MARGIN, pageHeight - MARGIN);
            PdfDocument.Page page = document.startPage(new PdfDocument.PageInfo.Builder(
                    pageWidth, pageHeight, 1).setContentRect(content).create());
            try {
                drawCalendar(page.getCanvas());
            } finally {
                document.finishPage(page);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.writeTo(out);
            return out.toByteArray();
        } finally {
            document.close();
        }
    }

    private void drawCalendar(Canvas canvas) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(15);
        canvas.drawText("Calendar  |  " + title, 0, 15, paint);
        paint.setTypeface(Typeface.DEFAULT);
        paint.setTextSize(9);
        paint.setTextAlign(Paint.Align.CENTER);
        for (int col = 0; col < calendar.months; col++) {
            YearMonth month = calendar.first.plusMonths(col);
            canvas.drawText(month.format(MONTH), left(col) + columnWidth / 2, GRID_TOP - 5, paint);
        }
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setColor(0xff858585);
        line.setStrokeWidth(0.35f);
        line.setStyle(Paint.Style.STROKE);
        TextPaint appointment = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        appointment.setTextSize(8);
        float textWidth = columnWidth - DAY_NUMBER - CELL_END_PAD;
        for (int row = 0; row < calendar.rows; row++) {
            float y = GRID_TOP + row * rowHeight;
            float baseline = y + rowHeight / 2 + 3;
            paint.setColor(Color.BLACK);
            paint.setTextSize(8);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(WEEKDAYS[row % 7], GUTTER / 2f, baseline, paint);
            canvas.drawText(WEEKDAYS[row % 7], width - GUTTER / 2f, baseline, paint);
            paint.setTextAlign(Paint.Align.LEFT);
            for (int col = 0; col < calendar.months; col++) {
                YearMonth month = calendar.first.plusMonths(col);
                int day = row - PrintCalendar.offset(month) + 1;
                if (day < 1 || day > month.lengthOfMonth()) continue;
                float x = left(col);
                if (row % 7 >= 5) {
                    paint.setColor(0xffe6e6e6);
                    canvas.drawRect(x, y, x + columnWidth, y + rowHeight, paint);
                }
                canvas.drawRect(x, y, x + columnWidth, y + rowHeight, line);
                paint.setColor(Color.BLACK);
                canvas.drawText(Integer.toString(day), x + 3, baseline, paint);
                String value = calendar.appointment(month.atDay(day));
                if (value != null) {
                    String label = TextUtils.ellipsize(value, appointment, textWidth, TextUtils.TruncateAt.END).toString();
                    canvas.drawText(label, x + DAY_NUMBER, baseline, appointment);
                }
            }
        }
    }

    private float left(int column) {
        return GUTTER + column * columnWidth;
    }
}
