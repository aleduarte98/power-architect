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
package ca.sqlpower.architect;

import java.util.Locale;
import java.util.prefs.Preferences;

/**
 * Decides which language the application uses, and sets it as the default
 * locale. The message bundles are loaded in static initializers, so
 * {@link #install(Preferences)} has to be called before any class with
 * translated text is touched.
 */
public final class ArchitectLocale {

    /** The languages that have message bundles. */
    private static final String[] LANGUAGES = { "en", "es", "de", "ko", "ru", "pt" };

    /** Same value as ArchitectSwingUserSettings.DEFAULT_LOCALE. */
    private static final String PREFS_KEY = "SwingUserSettings.DEFAULT_LOCALE";

    /** The locale the operating system gave us, before anything changed it. */
    private static final Locale SYSTEM_LOCALE = Locale.getDefault();

    private ArchitectLocale() {
        // static methods only
    }

    public static Locale[] getSupportedLocales() {
        Locale[] locales = new Locale[LANGUAGES.length];
        for (int i = 0; i < LANGUAGES.length; i++) {
            locales[i] = new Locale(LANGUAGES[i]);
        }
        return locales;
    }

    /**
     * Interprets a saved language preference. Earlier versions could save the
     * display name of the language ("español") instead of its code, so both are
     * accepted. Falls back to the system locale when the value is missing or
     * not understood.
     */
    public static Locale resolve(String saved) {
        if (saved == null || saved.trim().length() == 0) return SYSTEM_LOCALE;
        String value = saved.trim();
        String code = value.split("[_-]")[0];
        for (Locale l : getSupportedLocales()) {
            if (l.getLanguage().equalsIgnoreCase(code)
                    || l.getDisplayLanguage(l).equalsIgnoreCase(value)
                    || l.getDisplayLanguage(Locale.ENGLISH).equalsIgnoreCase(value)
                    || l.getDisplayLanguage(SYSTEM_LOCALE).equalsIgnoreCase(value)) {
                // keep the country of the system when the language is the same
                return l.getLanguage().equals(SYSTEM_LOCALE.getLanguage()) ? SYSTEM_LOCALE : l;
            }
        }
        return SYSTEM_LOCALE;
    }

    public static Locale install(Preferences prefs) {
        Locale l = resolve(prefs.get(PREFS_KEY, null));
        Locale.setDefault(l);
        return l;
    }
}
