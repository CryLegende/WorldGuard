/*
 * WorldGuard, a suite of tools for Minecraft
 * Copyright (C) sk89q <http://www.sk89q.com>
 * Copyright (C) WorldGuard team and contributors
 *
 * This program is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Lesser General Public License as published by the
 * Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE. See the GNU Lesser General Public License
 * for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */

package com.sk89q.worldguard.util;

import org.junit.jupiter.api.Test;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

public class NormalTest {

    /** The general path, as it was before the ASCII shortcut. */
    private static String reference(String name) {
        return Normalizer.normalize(name.toLowerCase(), Normalizer.Form.NFC);
    }

    @Test
    public void testKnownNames() {
        assertEquals("superiorworld", Normal.normalize("SuperiorWorld"));
        assertEquals("island_00000000-0000-0000-0000-000000000000_normal",
                Normal.normalize("island_00000000-0000-0000-0000-000000000000_normal"));
        assertEquals("__global__", Normal.normalize("__global__"));
        assertEquals("spawn_the_end", Normal.normalize("Spawn_The_End"));
        assertEquals("", Normal.normalize(""));
    }

    @Test
    public void testLowercaseAsciiIsReturnedAsIs() {
        String name = "island_abc_normal";
        assertSame(name, Normal.normalize(name));
    }

    @Test
    public void testNonAsciiStillNormalized() {
        // "e" + combining acute accent must become the single code point
        assertEquals("caf\u00e9", Normal.normalize("Cafe\u0301"));
        assertEquals("\u00e9t\u00e9", Normal.normalize("\u00c9T\u00c9"));
    }

    @Test
    public void testSameAsGeneralPathForRandomStrings() {
        Random random = new Random(42);
        String alphabet = "abcXYZ019_-. IiHh\u00c9\u00e9\u0130\u0131e\u0301";
        for (int i = 0; i < 20000; i++) {
            int length = random.nextInt(12);
            StringBuilder builder = new StringBuilder();
            for (int j = 0; j < length; j++) {
                builder.append(alphabet.charAt(random.nextInt(alphabet.length())));
            }
            String name = builder.toString();
            assertEquals(reference(name), Normal.normalize(name), "for \"" + name + "\"");
        }
    }

    @Test
    public void testSameAsGeneralPathInTurkishLocale() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            for (String name : new String[] {"SuperiorWorld", "TITLE", "Island", "world_nether", "ICE"}) {
                assertEquals(reference(name), Normal.normalize(name), name);
            }
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    public void testNormalEquality() {
        assertEquals(Normal.normal("SuperiorWorld"), Normal.normal("superiorworld"));
        assertEquals("SuperiorWorld", Normal.normal("SuperiorWorld").getName());
        assertEquals("superiorworld", Normal.normal("SuperiorWorld").getNormal());
    }
}
