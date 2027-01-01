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
package com.b3dgs.voltagedamper.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CustomShader;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FilterPass;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.ShaderInput;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.voltagedamper.Game;

/**
 * Test {@link Shaders}, {@link Gloss}, {@link Solder} and {@link Bloom}.
 */
final class ShadersTest
{
    /** A gray metal. */
    private static final int METAL = 0xFFA0A0A0;
    /** The normal of what faces the eye. */
    private static final int FLAT = 0xFF8080FF;
    /** The normal of what turns to the right. */
    private static final int RIGHT = 0xFFFF80FF;

    /** The game resources. */
    private final Resources resources = Game.createResources();

    /**
     * Create the test.
     */
    ShadersTest()
    {
        super();
    }

    /**
     * A pixel of a picture whose detail is the same everywhere.
     * 
     * @param color The color of the pixel.
     * @param detail The color of the detail.
     * @param values The parameters.
     */
    private record Pixel(int color, int detail, float... values) implements ShaderInput
    {
        @Override
        public float getX()
        {
            return 10.0F;
        }

        @Override
        public float getY()
        {
            return 10.0F;
        }

        @Override
        public int getWidth()
        {
            return 20;
        }

        @Override
        public int getHeight()
        {
            return 20;
        }

        @Override
        public int getColor()
        {
            return color;
        }

        @Override
        public int getTexel(float x, float y)
        {
            return color;
        }

        @Override
        public int getDetail(float u, float v)
        {
            return detail;
        }

        @Override
        public float getValue(int index)
        {
            return values[index];
        }
    }

    /**
     * Get the gloss of a pixel under a lamp.
     * 
     * @param color The color of the pixel.
     * @param relief The normal of the pixel.
     * @param lampX The place of the lamp, horizontally.
     * @return The color.
     */
    private static int shine(int color, int relief, float lampX)
    {
        final ShaderInput pixel = new Pixel(color, relief, lampX, 10.0F, 100.0F, 1.0F, 0.0F, 0.0F, 20.0F, 20.0F);
        return new Gloss(true).getCpuShader().shade(pixel);
    }

    /**
     * Get a pixel being soldered.
     * 
     * @param noise The noise there, as a gray color.
     * @param progress The share of the work done.
     * @return The color.
     */
    private static int solder(int noise, float progress)
    {
        return new Solder().getCpuShader().shade(new Pixel(METAL, noise, progress));
    }

    /**
     * Read a file of a shader.
     * 
     * @param key The file.
     * @return The text.
     * @throws IOException If the file cannot be read.
     */
    private String read(ResourceKey key) throws IOException
    {
        try (InputStream input = resources.open(key))
        {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /**
     * Test that what is flat shines right under the lamp, that what turns to the lamp shines at a distance and what
     * turns away does not, that metal shines more than plastic, and that what is transparent stays so.
     */
    @Test
    void testGloss()
    {
        assertTrue((shine(METAL, FLAT, 10.0F) & 0xFF) > (METAL & 0xFF));
        assertEquals(METAL, shine(METAL, FLAT, 400.0F));
        assertTrue((shine(METAL, RIGHT, 400.0F) & 0xFF) > (METAL & 0xFF));
        assertEquals(METAL, shine(METAL, RIGHT, -400.0F));
        assertTrue((shine(0xFF202020, FLAT, 10.0F) & 0xFF) - 0x20 < (shine(METAL, FLAT, 10.0F) & 0xFF) - 0xA0);
        assertEquals(0x00A0A0A0, shine(0x00A0A0A0, FLAT, 10.0F));
        assertNull(new Gloss(false).getCpuShader());
    }

    /**
     * Test that a component is a ghost before the work, itself after it, and that the solder glows in between.
     */
    @Test
    void testSolder()
    {
        assertTrue(solder(0xFF808080, 0.0F) >>> 24 < 0x80);
        assertEquals(METAL, solder(0xFF808080, 1.0F));
        assertEquals(METAL, solder(0xFFFFFFFF, 1.0F));

        final int molten = solder(0xFF808080, 0.4F);

        assertEquals(0xFFFF, molten >>> 16);
        assertTrue((molten & 0xFF) < 0xA0);
    }

    /**
     * Test that the files of the shaders are in the resources and read every parameter.
     * 
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testFiles() throws IOException
    {
        for (final CustomShader shader : List.of(new Gloss(true), new Solder()))
        {
            final String text = read(shader.getFragmentShader());

            assertTrue(text.contains("vec4 shade(vec2 pixel, vec4 color)"));
            for (final FilterParameter parameter : shader.getParameters())
            {
                assertTrue(text.contains(parameter.name()), parameter.name());
            }
        }
        final Bloom bloom = new Bloom();
        final StringBuilder passes = new StringBuilder();
        for (final FilterPass pass : bloom.getPasses())
        {
            passes.append(read(pass.shader()));
        }
        for (final FilterParameter parameter : bloom.getParameters())
        {
            assertTrue(passes.toString().contains("uniform float " + parameter.name() + ";"), parameter.name());
        }
        assertNotNull(bloom.getCpuFilter());
    }

    /**
     * Test that the shaders are registered on a renderer, twice without harm, that an entry takes its material, and
     * that the bloom is a stage of the frame with the surge of the moment.
     */
    @Test
    void testEffects()
    {
        final RecordingBackend renderer = new RecordingBackend();
        Shaders.register(renderer);
        final Shaders shaders = Shaders.register(renderer);
        final CommandBuffer commands = new CommandBuffer(320, 180, 4);
        final RenderCommand command = new RenderCommand();
        final int texture = renderer.getTextureStore().create(1, 1, new int[1]);

        commands.add(texture, 0, 0, 1, 1);
        shaders.shine(commands, Relief.ofSquare(texture, 1), 1.0, 2.0, 3.0, 0.5);
        commands.add(texture, 0, 0, 1, 1);
        shaders.solder(commands, texture, 0.5);
        shaders.update(true, 0.1);
        shaders.bloom(commands, 0);

        commands.read(0, command);
        assertEquals(Gloss.class, command.getShader().getClass());
        commands.read(1, command);
        assertEquals(Solder.class, command.getShader().getClass());
        assertEquals(1, commands.getStageCount());
        assertEquals(1.0F, renderer.getParameter(Bloom.FILTER, Bloom.SURGE.name()));
    }
}
