/*
 * Copyright (c) 2008, SQL Power Group Inc.
 *
 * This file is part of Power*Architect.
 *
 * Power*Architect is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * Power*Architect is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>. 
 */
package ca.sqlpower.architect.swingui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;
import java.awt.font.FontRenderContext;
import java.awt.geom.Line2D;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.event.AncestorEvent;
import javax.swing.event.AncestorListener;

import ca.sqlpower.architect.swingui.ColourChooser.ColourListener;

/**
 * Paints the notes that are pinned to the tables of a play pen, and lets the
 * user write, drag, resize and delete them.
 */
public class TableNotes {

    private static final int PADDING = 9;
    private static final int PIN_ROOM = 9;
    private static final int FOLD = 12;
    private static final int RESIZE_BORDER = 8;
    private static final FontRenderContext METRICS = new FontRenderContext(null, true, true);
    private static final BasicStroke LINK_STROKE =
        new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[] { 2f, 4f }, 0f);

    private final PlayPen playPen;

    // the note the mouse is holding, if any
    private TablePane heldPane;
    private int heldIndex;
    private TableNote heldNote;
    private Point heldFrom;
    private boolean resizing;
    private boolean cursorChanged;

    TableNotes(PlayPen playPen) {
        this.playPen = playPen;
    }

    // ----------------------------- measurements ------------------------------

    private static Font fontFor(TablePane tp) {
        Font font = tp.getFont();
        return font == null ? new Font(Font.DIALOG, Font.PLAIN, 12) : font.deriveFont(Font.PLAIN);
    }

    private static int lineHeight(Font font) {
        return (int) Math.ceil(font.getLineMetrics("Ág", METRICS).getHeight()); //$NON-NLS-1$
    }

    /** Splits the text in lines that fit in the given width. */
    static List<String> wrap(String text, Font font, int width) {
        List<String> lines = new ArrayList<String>();
        for (String paragraph : text.replace("\r", "").replace('\t', ' ').split("\n", -1)) { //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            int start = 0;
            while (true) {
                int end = paragraph.length();
                if (font.getStringBounds(paragraph, start, end, METRICS).getWidth() > width) {
                    // the longest beginning that fits
                    int fits = start + 1;
                    int tooLong = end;
                    while (tooLong - fits > 1) {
                        int middle = (fits + tooLong) / 2;
                        if (font.getStringBounds(paragraph, start, middle, METRICS).getWidth() > width) {
                            tooLong = middle;
                        } else {
                            fits = middle;
                        }
                    }
                    end = fits;
                    int space = paragraph.lastIndexOf(' ', end);
                    if (space > start) end = space;
                    else if (Character.isLowSurrogate(paragraph.charAt(end)) && end - start > 1) end--;
                }
                lines.add(paragraph.substring(start, end));
                start = end;
                while (start > 0 && start < paragraph.length() && paragraph.charAt(start) == ' ') start++;
                if (start >= paragraph.length()) break;
            }
        }
        return lines;
    }

    /** The height that is needed to show all the text of the note. */
    static int height(TablePane tp, TableNote note) {
        Font font = fontFor(tp);
        int lines = wrap(note.getText(), font, note.getWidth() - 2 * PADDING).size();
        return PIN_ROOM + 2 * PADDING + lines * lineHeight(font);
    }

    /** The place of the note in the play pen, without zoom. */
    static Rectangle bounds(TablePane tp, TableNote note) {
        return new Rectangle(tp.getX() + note.getX(), tp.getY() + note.getY(), note.getWidth(), height(tp, note));
    }

    /** The note as the user is seeing it now, maybe in the middle of a drag. */
    private TableNote visible(TablePane tp, int index) {
        return tp == heldPane && index == heldIndex && heldNote != null ? heldNote : tp.getNotes().get(index);
    }

    /** Makes the rectangle bigger to include all the notes. */
    void addTo(Rectangle area) {
        for (TablePane tp : playPen.getContentPane().getChildren(TablePane.class)) {
            for (int i = 0; i < tp.getNotes().size(); i++) {
                Rectangle b = bounds(tp, visible(tp, i));
                b.grow(6, 6);
                area.add(b);
            }
        }
    }

    // -------------------------------- painting -------------------------------

    void paint(Graphics2D g2) {
        paint(g2, true); // the threads go below all the notes
        paint(g2, false);
    }

    private void paint(Graphics2D g2, boolean threads) {
        for (TablePane tp : playPen.getContentPane().getChildren(TablePane.class)) {
            for (int i = 0; i < tp.getNotes().size(); i++) {
                TableNote note = visible(tp, i);
                Rectangle b = bounds(tp, note);
                Rectangle clip = new Rectangle(b);
                clip.add(tp.getBounds());
                if (g2.hitClip(clip.x - 6, clip.y - 6, clip.width + 12, clip.height + 12)) {
                    if (threads) {
                        paintThread(g2, tp, b);
                    } else {
                        paint(g2, tp, note, b);
                    }
                }
            }
        }
    }

    private void paintThread(Graphics2D g2, TablePane tp, Rectangle b) {
        Stroke oldStroke = g2.getStroke();
        ArchitectTheme.Palette palette = ArchitectTheme.getPalette(playPen);

        Rectangle table = tp.getBounds();
        if (!table.intersects(b)) {
            // a dotted line shows which table it belongs to
            Point pin = new Point(b.x + b.width / 2, b.y + PIN_ROOM);
            Point near = new Point(Math.max(table.x, Math.min(table.x + table.width, pin.x)),
                    Math.max(table.y, Math.min(table.y + table.height, pin.y)));
            g2.setStroke(LINK_STROKE);
            g2.setColor(palette.mutedText);
            g2.draw(new Line2D.Double(pin.x, pin.y, near.x, near.y));
            g2.setStroke(oldStroke);
        }
    }

    private void paint(Graphics2D g2, TablePane tp, TableNote note, Rectangle b) {
        Font oldFont = g2.getFont();
        Color colour = note.getColour();
        Color ink = ArchitectTheme.contrast(Color.BLACK, colour) >= 7 ? new Color(0x2b2b2b) : Color.WHITE;
        if (ink != Color.WHITE || ArchitectTheme.contrast(Color.WHITE, colour) < 4) {
            ink = ArchitectTheme.contrast(new Color(0x2b2b2b), colour) >= ArchitectTheme.contrast(Color.WHITE, colour)
                    ? new Color(0x2b2b2b) : Color.WHITE;
        }
        int right = b.x + b.width;
        int bottom = b.y + b.height;
        Shape body = new Polygon(new int[] { b.x, right, right, right - FOLD, b.x },
                new int[] { b.y, b.y, bottom - FOLD, bottom, bottom }, 5);
        g2.setColor(new Color(0, 0, 0, 45));
        g2.translate(2, 3);
        g2.fill(body);
        g2.translate(-2, -3);
        g2.setColor(colour);
        g2.fill(body);
        g2.setColor(colour.darker());
        g2.fill(new Polygon(new int[] { right, right - FOLD, right - FOLD },
                new int[] { bottom - FOLD, bottom - FOLD, bottom }, 3));

        // the pin
        int px = b.x + b.width / 2;
        g2.setColor(new Color(0, 0, 0, 60));
        g2.fillOval(px - 4, b.y - 1, 10, 10);
        g2.setColor(new Color(0xd64541));
        g2.fillOval(px - 5, b.y - 3, 10, 10);
        g2.setColor(new Color(255, 255, 255, 170));
        g2.fillOval(px - 3, b.y - 1, 3, 3);

        Font font = fontFor(tp);
        g2.setFont(font);
        g2.setColor(ink);
        FontMetrics metrics = g2.getFontMetrics(font);
        int y = b.y + PIN_ROOM + PADDING + metrics.getAscent();
        for (String line : wrap(note.getText(), font, note.getWidth() - 2 * PADDING)) {
            g2.drawString(line, b.x + PADDING, y);
            y += lineHeight(font);
        }
        g2.setFont(oldFont);
    }

    // --------------------------------- mouse ---------------------------------

    /**
     * Handles the event if it is for a note.
     *
     * @return true if nobody else should get it
     */
    boolean process(MouseEvent e) {
        if (heldPane != null) {
            if (e.getID() == MouseEvent.MOUSE_DRAGGED) {
                drag(e);
                return true;
            } else if (e.getID() == MouseEvent.MOUSE_RELEASED) {
                release(e);
                return true;
            }
        }
        if (e.getID() != MouseEvent.MOUSE_PRESSED && e.getID() != MouseEvent.MOUSE_CLICKED
                && e.getID() != MouseEvent.MOUSE_MOVED) {
            return false;
        }

        Point p = playPen.unzoomPoint(new Point(e.getPoint()));
        List<TablePane> panes = playPen.getContentPane().getChildren(TablePane.class);
        for (int t = panes.size() - 1; t >= 0; t--) {
            TablePane tp = panes.get(t);
            for (int i = tp.getNotes().size() - 1; i >= 0; i--) {
                Rectangle b = bounds(tp, tp.getNotes().get(i));
                if (!b.contains(p)) continue;
                boolean onBorder = p.x > b.x + b.width - RESIZE_BORDER;
                if (e.getID() == MouseEvent.MOUSE_MOVED) {
                    playPen.setCursor(Cursor.getPredefinedCursor(
                            onBorder ? Cursor.E_RESIZE_CURSOR : Cursor.HAND_CURSOR));
                    cursorChanged = true;
                    // the others may be following the mouse
                    return false;
                } else if (e.getID() == MouseEvent.MOUSE_PRESSED) {
                    playPen.requestFocus();
                    heldPane = tp;
                    heldIndex = i;
                    heldNote = null;
                    heldFrom = p;
                    resizing = onBorder;
                    maybeShowPopup(e);
                } else if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                    edit(tp, i);
                }
                return true;
            }
        }
        if (cursorChanged && e.getID() == MouseEvent.MOUSE_MOVED) {
            playPen.setCursor(null);
            cursorChanged = false;
        }
        return false;
    }

    private void drag(MouseEvent e) {
        if (!SwingUtilities.isLeftMouseButton(e)) return;
        Point p = playPen.unzoomPoint(new Point(e.getPoint()));
        int dx = p.x - heldFrom.x;
        int dy = p.y - heldFrom.y;
        if (heldNote == null && Math.abs(dx) + Math.abs(dy) < 3) return;
        TableNote original = heldPane.getNotes().get(heldIndex);
        if (resizing) {
            heldNote = original.withWidth(original.getWidth() + dx);
        } else {
            // it can't leave the play pen
            heldNote = original.at(Math.max(-heldPane.getX(), original.getX() + dx),
                    Math.max(-heldPane.getY(), original.getY() + dy));
        }
        playPen.revalidate();
        playPen.repaint();
    }

    private void release(MouseEvent e) {
        TablePane tp = heldPane;
        int index = heldIndex;
        TableNote moved = heldNote;
        if (moved == null) maybeShowPopup(e);
        heldPane = null;
        heldNote = null;
        if (moved != null) tp.setNote(index, moved);
    }

    private void maybeShowPopup(MouseEvent e) {
        if (!e.isPopupTrigger()) return;
        final TablePane tp = heldPane;
        final int index = heldIndex;
        JPopupMenu popup = new JPopupMenu();
        popup.add(new AbstractAction(Messages.getString("UI.note.edit")) { //$NON-NLS-1$
            public void actionPerformed(ActionEvent evt) {
                edit(tp, index);
            }
        });
        JMenu colours = new JMenu(Messages.getString("UI.note.colour")); //$NON-NLS-1$
        colours.add(new ColourChooser(TableNote.COLOURS, 4, playPen, new ColourListener() {
            public void colourChosen(Color colour) {
                TableNote note = tp.getNotes().get(index);
                tp.setNote(index, note.withText(note.getText(), colour));
            }
        }));
        popup.add(colours);
        popup.addSeparator();
        popup.add(new AbstractAction(Messages.getString("UI.note.delete")) { //$NON-NLS-1$
            public void actionPerformed(ActionEvent evt) {
                tp.removeNote(index);
            }
        });
        popup.show(playPen, e.getX(), e.getY());
    }

    // --------------------------------- editor --------------------------------

    /** Asks for the text of a new note, and pins it under the given table. */
    static void create(TablePane tp) {
        TableNote note = ask(tp, new TableNote("", null, 0, 0, TableNote.DEFAULT_WIDTH)); //$NON-NLS-1$
        if (note != null && note.getText().trim().length() > 0) tp.addNote(note);
    }

    static void edit(TablePane tp, int index) {
        TableNote note = ask(tp, tp.getNotes().get(index));
        if (note == null) return;
        if (note.getText().trim().length() == 0) {
            tp.removeNote(index);
        } else {
            tp.setNote(index, note);
        }
    }

    private static TableNote ask(TablePane tp, TableNote note) {
        final JTextArea text = new JTextArea(note.getText(), 7, 34);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setForeground(new Color(0x2b2b2b));
        text.setCaretColor(new Color(0x2b2b2b));
        text.setBackground(note.getColour());
        text.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        text.addAncestorListener(new AncestorListener() {
            public void ancestorAdded(AncestorEvent event) {
                // JOptionPane gives the focus to its button
                SwingUtilities.invokeLater(new Runnable() {
                    public void run() {
                        text.requestFocusInWindow();
                    }
                });
            }
            public void ancestorMoved(AncestorEvent event) { }
            public void ancestorRemoved(AncestorEvent event) { }
        });
        JLabel label = new JLabel(Messages.getString("UI.note.colour")); //$NON-NLS-1$
        ColourChooser colours = new ColourChooser(TableNote.COLOURS, 8, null, new ColourListener() {
            public void colourChosen(Color colour) {
                text.setBackground(colour);
                text.requestFocusInWindow();
            }
        });
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        JScrollPane scroll = new JScrollPane(text);
        scroll.setAlignmentX(0f);
        label.setAlignmentX(0f);
        label.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));
        colours.setAlignmentX(0f);
        colours.setMaximumSize(new Dimension(colours.getPreferredSize()));
        panel.add(scroll);
        panel.add(label);
        panel.add(colours);
        int answer = JOptionPane.showConfirmDialog(SwingUtilities.getWindowAncestor(tp.getPlayPen()), panel,
                Messages.getString("UI.note.title", tp.getName()), //$NON-NLS-1$
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        return answer == JOptionPane.OK_OPTION ? note.withText(text.getText(), text.getBackground()) : null;
    }
}
