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

import java.awt.Color;

/**
 * A sticky note pinned to a table of the play pen. It is immutable, and its
 * position is relative to the table so it follows the table when it moves.
 */
public final class TableNote {

    public static final int DEFAULT_WIDTH = 180;
    public static final int MIN_WIDTH = 90;
    public static final int MAX_WIDTH = 600;

    /** The first one is the default. */
    public static final Color[] COLOURS = {
        new Color(0xfff1a8), new Color(0xffd6a5), new Color(0xffc9c9), new Color(0xf8c8dc),
        new Color(0xdccbf5), new Color(0xc5dcff), new Color(0xc4eeea), new Color(0xd3f0c0)
    };

    private final String text;
    private final Color colour;
    private final int x;
    private final int y;
    private final int width;

    public TableNote(String text, Color colour, int x, int y, int width) {
        this.text = text == null ? "" : text; //$NON-NLS-1$
        this.colour = colour == null ? COLOURS[0] : colour;
        this.x = x;
        this.y = y;
        this.width = Math.max(MIN_WIDTH, Math.min(MAX_WIDTH, width));
    }

    public String getText() {
        return text;
    }

    public Color getColour() {
        return colour;
    }

    /** Horizontal distance from the left border of the table. */
    public int getX() {
        return x;
    }

    /** Vertical distance from the top border of the table. */
    public int getY() {
        return y;
    }

    /** The height depends on the text. */
    public int getWidth() {
        return width;
    }

    public TableNote withText(String newText, Color newColour) {
        return new TableNote(newText, newColour, x, y, width);
    }

    public TableNote at(int newX, int newY) {
        return new TableNote(text, colour, newX, newY, width);
    }

    public TableNote withWidth(int newWidth) {
        return new TableNote(text, colour, x, y, newWidth);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof TableNote)) return false;
        TableNote n = (TableNote) o;
        return text.equals(n.text) && colour.equals(n.colour) && x == n.x && y == n.y && width == n.width;
    }

    @Override
    public int hashCode() {
        return text.hashCode() * 31 + x * 7 + y;
    }
}
