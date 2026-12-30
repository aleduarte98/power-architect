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

import java.awt.AWTEvent;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/**
 * Zooms and moves around the play pen with a mouse or a touchpad:
 * <ul>
 * <li>Shift + wheel (or two fingers), or Ctrl + wheel: zoom at the pointer.
 * Windows reports the pinch gesture of a touchpad as Ctrl + wheel.
 * <li>wheel or two fingers: scroll in any direction.
 * <li>dragging with the middle button: move the diagram.
 * <li>Ctrl and +, - or 0: zoom in, zoom out and normal size.
 * </ul>
 */
public class PlayPenNavigation implements MouseWheelListener {

    public static final double MIN_ZOOM = 0.1;
    public static final double MAX_ZOOM = 4;
    private static final double STEP = 1.12;

    /**
     * Java also reports the horizontal scroll of a touchpad as Shift + wheel,
     * so the only way to know if the key is down is to watch the keyboard.
     */
    private static boolean shiftDown;
    private static boolean watchingKeyboard;

    private final PlayPen playPen;
    /** Where the middle button was pressed, on the screen, and the view at that moment. */
    private Point panFrom;
    private Point panView;

    private PlayPenNavigation(PlayPen playPen) {
        this.playPen = playPen;
    }

    static PlayPenNavigation install(PlayPen playPen) {
        watchKeyboard();
        PlayPenNavigation navigation = new PlayPenNavigation(playPen);
        playPen.addMouseWheelListener(navigation);
        navigation.bind("ZOOM KEY IN", STEP * STEP, //$NON-NLS-1$
                KeyEvent.VK_PLUS, KeyEvent.VK_ADD, KeyEvent.VK_EQUALS);
        navigation.bind("ZOOM KEY OUT", 1 / (STEP * STEP), //$NON-NLS-1$
                KeyEvent.VK_MINUS, KeyEvent.VK_SUBTRACT);
        navigation.bind("ZOOM KEY RESET", 0, KeyEvent.VK_0, KeyEvent.VK_NUMPAD0); //$NON-NLS-1$
        return navigation;
    }

    private static synchronized void watchKeyboard() {
        if (watchingKeyboard) return;
        watchingKeyboard = true;
        KeyboardFocusManager manager = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        manager.addKeyEventDispatcher(new KeyEventDispatcher() {
            public boolean dispatchKeyEvent(KeyEvent e) {
                shiftDown = e.isShiftDown();
                return false;
            }
        });
        manager.addPropertyChangeListener("focusedWindow", new PropertyChangeListener() { //$NON-NLS-1$
            public void propertyChange(PropertyChangeEvent evt) {
                // the key may be released while another program has the focus
                if (evt.getNewValue() == null) shiftDown = false;
            }
        });
    }

    private void bind(String name, final double factor, int... keys) {
        for (int key : keys) {
            playPen.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(
                    KeyStroke.getKeyStroke(key, InputEvent.CTRL_DOWN_MASK), name);
        }
        playPen.getActionMap().put(name, new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                Point centre = playPen.getMousePosition();
                if (centre == null) {
                    java.awt.Rectangle visible = playPen.getVisibleRect();
                    centre = new Point(visible.x + visible.width / 2, visible.y + visible.height / 2);
                }
                zoomAt(playPen, centre, factor == 0 ? 1 : playPen.getZoom() * factor);
            }
        });
    }

    // --------------------------------- wheel ---------------------------------

    public void mouseWheelMoved(MouseWheelEvent e) {
        if (e.isControlDown() || (e.isShiftDown() && shiftDown)) {
            double rotation = Math.max(-3, Math.min(3, e.getPreciseWheelRotation()));
            zoomAt(playPen, e.getPoint(), playPen.getZoom() * Math.pow(STEP, -rotation));
            e.consume();
            return;
        }
        // having a listener stops the scroll pane from getting the event
        JScrollPane scroll = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, playPen);
        if (scroll != null) {
            scroll.dispatchEvent(SwingUtilities.convertMouseEvent(playPen, e, scroll));
        }
    }

    /**
     * Changes the zoom keeping what is under the given point where it is.
     *
     * @param p a point of the play pen, in screen (zoomed) coordinates
     */
    static void zoomAt(PlayPen playPen, Point p, double newZoom) {
        double oldZoom = playPen.getZoom();
        newZoom = Math.max(Math.min(MIN_ZOOM, oldZoom), Math.min(Math.max(MAX_ZOOM, oldZoom), newZoom));
        if (newZoom == oldZoom) return;
        JViewport viewport = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, playPen);
        Point view = viewport == null ? null : viewport.getViewPosition();
        playPen.setZoom(newZoom);
        if (viewport == null) return;
        double scale = newZoom / oldZoom;
        // the size of the play pen has to be up to date before scrolling
        JComponent container = (JComponent) viewport.getParent();
        container.validate();
        moveTo(viewport, playPen, (int) Math.round(p.x * scale) - (p.x - view.x),
                (int) Math.round(p.y * scale) - (p.y - view.y));
    }

    private static void moveTo(JViewport viewport, PlayPen playPen, int x, int y) {
        Dimension size = playPen.getSize();
        Dimension visible = viewport.getExtentSize();
        viewport.setViewPosition(new Point(Math.max(0, Math.min(size.width - visible.width, x)),
                Math.max(0, Math.min(size.height - visible.height, y))));
    }

    // ----------------------------- middle button -----------------------------

    /**
     * @return true if the event was used to move the diagram, and nobody else
     *         should get it
     */
    boolean process(AWTEvent event) {
        if (!(event instanceof MouseEvent)) return false;
        MouseEvent e = (MouseEvent) event;
        JViewport viewport = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, playPen);
        if (viewport == null) return false;
        switch (e.getID()) {
        case MouseEvent.MOUSE_PRESSED:
            if (e.getButton() != MouseEvent.BUTTON2) return false;
            panFrom = e.getLocationOnScreen();
            panView = viewport.getViewPosition();
            playPen.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
            return true;
        case MouseEvent.MOUSE_DRAGGED:
            if (panFrom == null) return false;
            Point now = e.getLocationOnScreen();
            moveTo(viewport, playPen, panView.x + panFrom.x - now.x, panView.y + panFrom.y - now.y);
            return true;
        case MouseEvent.MOUSE_RELEASED:
            if (panFrom == null || e.getButton() != MouseEvent.BUTTON2) return false;
            panFrom = null;
            playPen.setCursor(null);
            return true;
        case MouseEvent.MOUSE_CLICKED:
            return e.getButton() == MouseEvent.BUTTON2;
        default:
            return false;
        }
    }
}
