/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.voltagedamper.save;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * Test {@link SettingsFile}, {@link SettingsCodec} and {@link Settings}.
 */
final class SettingsFileTest
{
    /** The saves, in memory. */
    private final SaveStore store = SaveStore.createOff(SaveStore.DEFAULT_READ_LIMIT);

    /**
     * Create the test.
     */
    SettingsFileTest()
    {
        super();
    }

    /**
     * Write the file, then read the settings.
     * 
     * @param text The content of the file.
     * @return The settings.
     */
    private Settings read(String text)
    {
        store.write(SettingsCodec.FILE, text.getBytes(StandardCharsets.UTF_8));
        return new SettingsFile(store, new Log()).get();
    }

    /**
     * Test that a first launch has the defaults, and that the next one has what was chosen.
     */
    @Test
    void testKept()
    {
        final SettingsFile file = new SettingsFile(store, new Log());

        assertEquals(Settings.DEFAULTS, file.get());

        final Settings chosen = Settings.DEFAULTS.withBoard("radio")
                                                 .withTheme("red")
                                                 .withLanguage("pt")
                                                 .withMusic(0)
                                                 .withEffects(Settings.VOLUMES)
                                                 .withFilters(false)
                                                 .withAutomatic(false);

        assertTrue(file.save(chosen));
        assertEquals(chosen, file.get());
        assertEquals(new Settings("radio", "red", "pt", 0, 10, false, false), new SettingsFile(store, new Log()).get());
    }

    /**
     * Test that a file that is no settings gives the defaults, and that a wrong member keeps the others.
     */
    @Test
    void testWrongFile()
    {
        assertEquals(Settings.DEFAULTS, read("not a file"));
        assertEquals(Settings.DEFAULTS, read("{\"format\":\"game.board\",\"version\":1}"));
        assertEquals(Settings.DEFAULTS.withTheme("blue").withMusic(3),
                     read("{\"format\":\"game.settings\",\"version\":1,\"board\":\"console\",\"theme\":\"blue\","
                          + "\"language\":\"\",\"music\":3,\"effects\":99,\"filters\":true}"));
    }
}
