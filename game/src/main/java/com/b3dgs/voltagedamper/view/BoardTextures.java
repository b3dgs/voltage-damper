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
package com.b3dgs.voltagedamper.view;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.BoardLoader;
import com.b3dgs.voltagedamper.board.Placement;
import com.b3dgs.voltagedamper.board.UnitStart;
import com.b3dgs.voltagedamper.effect.Relief;
import com.b3dgs.voltagedamper.roster.Buildable;
import com.b3dgs.voltagedamper.roster.Catalog;

/**
 * The textures of a board in the colors of a theme, written by {@code game/src/assets/generate-board.py}: the board
 * in squares of {@value #CHUNK} cells with their relief, the sheet of the components with its relief, the small
 * picture of the whole board, the shadows of the components, the glow of a pulse and the noise of the solder, with the
 * shapes drawn beside them. Their owner closes them.
 */
public final class BoardTextures implements AutoCloseable
{
    /** Side of a square of the board, in cells. */
    public static final int CHUNK = 16;
    /** Side of the picture of a square of the board, in pixels. */
    public static final int CHUNK_PIXELS = CHUNK * BoardView.ART;
    /** Pixels per cell of the small picture of the whole board. */
    public static final int MAP_SCALE = 4;
    /** Side of the glow, in pixels. */
    public static final int GLOW_SIZE = 128;
    /** The file of the places of the components. */
    private static final ResourceKey PARTS_FILE = new ResourceKey("parts/parts.json");
    /** The sheet of the components. */
    private static final ResourceKey SHEET_PICTURE = new ResourceKey("parts/parts.png");
    /** The relief of the sheet of the components. */
    private static final ResourceKey SHEET_RELIEF = new ResourceKey("parts/parts-normal.png");
    /** The shadows of the sheet of the components. */
    private static final ResourceKey SHEET_SHADOW = new ResourceKey("parts/parts-shadow.png");
    /** The pictures of the effects: the glow, the noise, the drops and their relief. */
    private static final ResourceKey[] EFFECTS = {new ResourceKey("effects/glow.png"),
                                                  new ResourceKey("effects/noise.png"),
                                                  new ResourceKey("effects/drops.png"),
                                                  new ResourceKey("effects/drops-normal.png")};
    /** The rank of the drops in these. */
    private static final int DROPS = 2;
    /** The format of the file of the components. */
    private static final String FORMAT = "game.parts";
    /** Member of the file of the components: its format. */
    private static final String KEY_FORMAT = "format";
    /** Member of the file of the components: the width of the sheet or of a component. */
    private static final String KEY_WIDTH = "width";
    /** Member of the file of the components: the height of the sheet or of a component. */
    private static final String KEY_HEIGHT = "height";
    /** Between the parts of the name of a picture. */
    private static final String SEPARATOR = "-";
    /** The most pixels of one picture. */
    private static final int MAX_PIXELS = 1 << 22;

    /** The store of the renderer. */
    private final TextureStore store;
    /** <code>true</code> once the shapes are released. */
    private boolean closed;
    /** Every texture created, to release. */
    private final List<Integer> created = new ArrayList<>();
    /** The relief of the components, by name. */
    private final Map<String, Relief> partReliefs = new HashMap<>();
    /** The relief of the squares of the board, row after row from the top. */
    private final List<Relief> chunkReliefs = new ArrayList<>();
    /** The places of the components in their sheet, by name. */
    private final Map<String, PartPicture> parts = new HashMap<>();
    /** The squares of the board, row after row from the top. */
    private final int[] chunks;
    /** The relief of the squares of the board. */
    private final int[] reliefs;
    /** The number of squares in a row. */
    private final int columns;
    /** The number of rows of squares. */
    private final int rows;
    /** The sheet of the components. */
    private final int sheet;
    /** The relief of the sheet of the components. */
    private final int sheetRelief;
    /** The shadows of the sheet of the components. */
    private final int sheetShadow;
    /** The small picture of the whole board. */
    private final int map;
    /** The pictures of the effects. */
    private final int[] effectTextures = new int[EFFECTS.length];
    /** The shapes. */
    private final Shapes shapes;
    /** The font. */
    private final StrokeFont font;

    /**
     * Load the textures of a board. A failure releases those already created.
     * 
     * @param resources The game resources.
     * @param store The store of the renderer.
     * @param board The board.
     * @param theme The name of the theme of its pictures.
     * @throws DefinitionException If a file is invalid, or a component or a unit has no picture.
     * @throws ResourceException If a file cannot be read.
     */
    public BoardTextures(Resources resources, TextureStore store, Board board, String theme)
    {
        super();
        this.store = store;
        font = StrokeFont.load(resources);
        columns = (board.width() + CHUNK - 1) / CHUNK;
        rows = (board.height() + CHUNK - 1) / CHUNK;
        chunks = new int[columns * rows];
        reliefs = new int[columns * rows];
        final String prefix = BoardLoader.FOLDER + "/" + board.name() + SEPARATOR;
        final String colored = prefix + theme + SEPARATOR;
        shapes = new Shapes(store);
        boolean loaded = false;
        try
        {
            for (int row = 0; row < rows; row++)
            {
                for (int column = 0; column < columns; column++)
                {
                    final String place = column + SEPARATOR + row;
                    chunks[row * columns + column] = load(resources, new ResourceKey(colored + place + ".png"));
                    final ResourceKey relief = new ResourceKey(prefix + place + "-normal.png");
                    final int texture = load(resources, relief);
                    reliefs[row * columns + column] = texture;
                    chunkReliefs.add(Relief.ofSquare(texture, CHUNK_PIXELS));
                }
            }
            map = load(resources, new ResourceKey(colored + "map.png"));
            sheet = load(resources, SHEET_PICTURE);
            sheetRelief = load(resources, SHEET_RELIEF);
            sheetShadow = load(resources, SHEET_SHADOW);
            for (int i = 0; i < effectTextures.length; i++)
            {
                effectTextures[i] = load(resources, EFFECTS[i]);
            }
            readParts(resources);
            checkPictures(board);
            loaded = true;
        }
        finally
        {
            if (!loaded)
            {
                close();
            }
        }
    }

    /**
     * Get a square of the board.
     * 
     * @param column The column of the square, from the left.
     * @param row The row of the square, from the top.
     * @return The texture.
     */
    public int getChunk(int column, int row)
    {
        return chunks[row * columns + column];
    }

    /**
     * Get the relief of a square of the board.
     * 
     * @param column The column of the square, from the left.
     * @param row The row of the square, from the top.
     * @return The texture of its normal map.
     */
    public int getRelief(int column, int row)
    {
        return reliefs[row * columns + column];
    }

    /**
     * Get where the relief of a square of the board is.
     * 
     * @param column The column of the square, from the left.
     * @param row The row of the square, from the top.
     * @return The relief.
     */
    public Relief getChunkRelief(int column, int row)
    {
        return chunkReliefs.get(row * columns + column);
    }

    /**
     * Get where the relief of a component is.
     * 
     * @param name The name of the component, one of the sheet.
     * @return The relief.
     */
    public Relief getPartRelief(String name)
    {
        return partReliefs.get(name);
    }

    /**
     * Get the number of squares in a row.
     * 
     * @return The count.
     */
    public int getColumns()
    {
        return columns;
    }

    /**
     * Get the number of rows of squares.
     * 
     * @return The count.
     */
    public int getRows()
    {
        return rows;
    }

    /**
     * Get the sheet of the components.
     * 
     * @return The texture.
     */
    public int getSheet()
    {
        return sheet;
    }

    /**
     * Get the relief of the sheet of the components.
     * 
     * @return The texture of its normal map.
     */
    public int getSheetRelief()
    {
        return sheetRelief;
    }

    /**
     * Get the shadows of the sheet of the components, black and soft, each one at the place of its component.
     * 
     * @return The texture.
     */
    public int getSheetShadow()
    {
        return sheetShadow;
    }

    /**
     * Get the gray noise, which repeats, that tells where the solder melts first.
     * 
     * @return The texture.
     */
    public int getNoise()
    {
        return effectTextures[1];
    }

    /**
     * Get the small picture of the whole board, {@value #MAP_SCALE} pixels per cell.
     * 
     * @return The texture.
     */
    public int getMap()
    {
        return map;
    }

    /**
     * Get the glow, a white disc fading to its edge, {@value #GLOW_SIZE} pixels wide.
     * 
     * @return The texture.
     */
    public int getGlow()
    {
        return effectTextures[0];
    }

    /**
     * Get the drops of water, a tile of two cells on two that repeats.
     * 
     * @return The texture.
     */
    public int getDrops()
    {
        return effectTextures[DROPS];
    }

    /**
     * Get the normal map of the drops of water.
     * 
     * @return The texture.
     */
    public int getDropsRelief()
    {
        return effectTextures[DROPS + 1];
    }

    /**
     * Get the shapes, released with the textures.
     * 
     * @return The shapes.
     */
    public Shapes getShapes()
    {
        return shapes;
    }

    /**
     * Get the font.
     * 
     * @return The font, which the shapes draw.
     */
    public StrokeFont getFont()
    {
        return font;
    }

    /**
     * Get the place of a component in the sheet.
     * 
     * @param name The name of the component.
     * @return Its place.
     * @throws DefinitionException If the sheet has no such component.
     */
    public PartPicture getPart(String name)
    {
        final PartPicture part = parts.get(name);
        if (part == null)
        {
            throw new DefinitionException("Unknown component", PARTS_FILE.path(), name);
        }
        return part;
    }

    /**
     * Release the textures and the shapes. Closing twice releases once.
     */
    @Override
    public void close()
    {
        for (int i = created.size() - 1; i >= 0; i--)
        {
            store.release(created.get(i).intValue());
        }
        created.clear();
        if (!closed)
        {
            closed = true;
            shapes.close();
        }
    }

    /**
     * Check that the sheet has the pictures of what a board holds and of what the player builds.
     * 
     * @param board The board.
     * @throws DefinitionException If one is missing.
     */
    private void checkPictures(Board board)
    {
        for (final Placement placement : board.placements())
        {
            getPart(placement.part());
        }
        for (final UnitStart unit : board.units())
        {
            getPart(unit.kind());
        }
        for (final Buildable kind : Catalog.getAll())
        {
            getPart(kind.getPart());
        }
    }

    /**
     * Load a picture as a texture.
     * 
     * @param resources The game resources.
     * @param key The picture.
     * @return The texture.
     * @throws ResourceException If the picture cannot be read.
     */
    private int load(Resources resources, ResourceKey key)
    {
        final PixelBuffer pixels;
        try (InputStream input = resources.open(key))
        {
            pixels = new PngDecoder(MAX_PIXELS).decode(input);
        }
        catch (final IOException exception)
        {
            throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception);
        }
        final int texture = store.create(pixels.getWidth(), pixels.getHeight(), pixels.copyPixels());
        created.add(Integer.valueOf(texture));
        return texture;
    }

    /**
     * Read the places of the components in their sheet.
     * 
     * @param resources The game resources.
     * @throws DefinitionException If the file is not of the format of the game, or not drawn for the cell of the view.
     */
    private void readParts(Resources resources)
    {
        final JsonObject root = resources.readJson(PARTS_FILE, new JsonReader()).asObject();
        if (!FORMAT.equals(root.get(KEY_FORMAT).asString()) || root.get("art").asInt() != BoardView.ART)
        {
            throw new DefinitionException("Not a " + FORMAT + " of " + BoardView.ART + " pixels per cell",
                                          root,
                                          PARTS_FILE.path(),
                                          KEY_FORMAT);
        }
        final JsonObject values = root.get("parts").asObject();
        final int wide = root.get(KEY_WIDTH).asInt();
        final int high = root.get(KEY_HEIGHT).asInt();
        for (int i = 0; i < values.size(); i++)
        {
            final JsonObject value = values.getValue(i).asObject();
            final int x = value.get("x").asInt();
            final int y = value.get("y").asInt();
            partReliefs.put(values.getKey(i), Relief.ofPart(sheetRelief, x, y, wide, high));
            parts.put(values.getKey(i),
                      new PartPicture(x,
                                      y,
                                      value.get(KEY_WIDTH).asInt(),
                                      value.get(KEY_HEIGHT).asInt(),
                                      value.get("rise").asInt()));
        }
    }
}
