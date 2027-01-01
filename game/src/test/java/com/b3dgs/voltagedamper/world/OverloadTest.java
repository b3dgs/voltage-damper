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
package com.b3dgs.voltagedamper.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.Game;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.FootprintSize;
import com.b3dgs.voltagedamper.board.Placement;
import com.b3dgs.voltagedamper.board.Source;
import com.b3dgs.voltagedamper.board.Trace;
import com.b3dgs.voltagedamper.board.UnitStart;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;

/**
 * Test the overloads, the fuses and the reset of {@link World}, {@link Breaker} and {@link Balance}. The board is one
 * line: a source, a Transformer, a small footprint, two Microprocessors, a small footprint and a relay.
 */
final class OverloadTest
{
    /** Precision of a time or of a share. */
    private static final double PRECISION = 1.0E-6;
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / Game.RATE;
    /** The Transformer, whose field ends at 19 cells. */
    private static final int TRANSFORMER = 0;
    /** The small footprint between the Transformer and the Microprocessors. */
    private static final int GATE = 1;
    /** The first Microprocessor. */
    private static final int MAKER = 2;
    /** The second Microprocessor. */
    private static final int OTHER = 3;
    /** The relay, whose field goes from 41 to 51 cells. */
    private static final int RELAY = 5;
    /** The number of units in a row. */
    private static final int ROW = 11;
    /** The number of units in the field of the Transformer. */
    private static final int UNITS = 2 * ROW;

    /**
     * Create the test.
     */
    OverloadTest()
    {
        super();
    }

    /**
     * Create the match.
     * 
     * @param gate The component between the Transformer and the Microprocessors.
     * @param link The component between the Microprocessors and the relay.
     * @return The match.
     */
    private static World createWorld(String gate, String link)
    {
        return createWorld(gate, link, UNITS);
    }

    /**
     * Create the match with some units in the field of the Transformer.
     * 
     * @param gate The component between the Transformer and the Microprocessors.
     * @param link The component between the Microprocessors and the relay.
     * @param count The number of units.
     * @return The match.
     */
    private static World createWorld(String gate, String link, int count)
    {
        final List<Footprint> footprints = List.of(new Footprint("T", 2, 8, FootprintSize.LARGE, false),
                                                   new Footprint("A", 10, 9, FootprintSize.SMALL, false),
                                                   new Footprint("U1", 20, 8, FootprintSize.LARGE, false),
                                                   new Footprint("U2", 30, 8, FootprintSize.LARGE, false),
                                                   new Footprint("B", 38, 9, FootprintSize.SMALL, false),
                                                   new Footprint("D", 45, 9, FootprintSize.SMALL, false));
        final List<String> parts = List.of("transformer", gate, "microprocessor", "microprocessor", link, "diode");
        final List<Placement> placements = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++)
        {
            placements.add(new Placement(footprints.get(i), parts.get(i), Side.PLAYER, 0));
        }
        final List<UnitStart> units = new ArrayList<>();
        for (int i = 0; i < count; i++)
        {
            units.add(new UnitStart("solderer", Side.PLAYER, 2 + i % ROW, 4 - i / ROW));
        }
        return new World(new Board("test",
                                   60,
                                   20,
                                   footprints,
                                   List.of(new Trace(0.3, new double[] {1.0, 10.0, 2.5, 10.0}),
                                           new Trace(0.3, new double[] {5.5, 9.5, 10.5, 9.5}),
                                           new Trace(0.3, new double[] {11.5, 9.5, 20.5, 9.5}),
                                           new Trace(0.3, new double[] {23.5, 9.5, 30.5, 9.5}),
                                           new Trace(0.3, new double[] {33.5, 9.5, 38.5, 9.5}),
                                           new Trace(0.3, new double[] {39.5, 9.5, 45.5, 9.5})),
                                   placements,
                                   List.of(new Source("S", 1.0, 10.0)),
                                   units));
    }

    /**
     * Get what the player has.
     * 
     * @param world The match.
     * @return The colony.
     */
    private static Colony own(World world)
    {
        return world.getColony(Side.PLAYER);
    }

    /**
     * Play the match.
     * 
     * @param world The match.
     * @param seconds The time to play.
     */
    private static void play(World world, double seconds)
    {
        final long steps = Math.round(seconds * Game.RATE);
        for (long i = 0; i < steps; i++)
        {
            world.update(STEP);
        }
    }

    /**
     * Order all the units to move, which draws more than what is left of the supply once a Microprocessor works.
     * 
     * @param world The match.
     */
    private static void overload(World world)
    {
        assertTrue(own(world).make(MAKER, UnitKind.SOLDERER));
        assertTrue(own(world).make(OTHER, UnitKind.SOLDERER));
        for (int i = 0; i < UNITS; i++)
        {
            assertTrue(own(world).order(i, 2.5 + i % ROW, 14.5 + i / ROW));
        }
        world.update(STEP);
    }

    /**
     * Test that the grid stands a load up to its supply, and how near an overload it is.
     */
    @Test
    void testStress()
    {
        final World world = createWorld("fuse", "fuse");
        final int rest = UNITS * UnitKind.SOLDERER.getRestDraw() + ComponentKind.RELAY.getDraw();

        assertEquals(rest, own(world).getLoad());
        assertEquals(rest / (double) own(world).getSupply(), own(world).getStress(), PRECISION);

        assertTrue(own(world).make(MAKER, UnitKind.SOLDERER));
        assertTrue(own(world).make(OTHER, UnitKind.SOLDERER));
        world.update(STEP);

        assertEquals(rest + 2 * ComponentKind.MICROPROCESSOR.getDraw(), own(world).getLoad());
        assertFalse(own(world).getBreaker().isTripped());
        assertFalse(own(world).reset());
        assertEquals(0.0, own(world).getBreaker().getDark(), PRECISION);
    }

    /**
     * Test that an overload trips the section behind a fuse that draws the most, with what is fed through it, and
     * leaves the Transformer and its field.
     */
    @Test
    void testFuse()
    {
        final World world = createWorld("fuse", "fuse");
        final PowerGrid grid = own(world).getGrid();
        final int copper = own(world).getCopper();
        overload(world);

        assertTrue(own(world).getBreaker().isTripped());
        assertTrue(grid.isTripped(MAKER));
        assertTrue(grid.isTripped(OTHER));
        assertFalse(grid.isTripped(RELAY));
        assertFalse(grid.isPowered(RELAY));
        assertTrue(grid.isPowered(TRANSFORMER));
        assertTrue(grid.isBlown(GATE));
        assertTrue(world.getUnit(0).isControlled());
        assertTrue(own(world).getLoad() <= own(world).getSupply());
        assertEquals(copper, own(world).getCopper());
        assertEquals(0, own(world).getWorkshop(MAKER).getCount());
        assertEquals(0.0, own(world).getWorkshop(MAKER).getProgress(), PRECISION);
        assertFalse(own(world).make(MAKER, UnitKind.SOLDERER));
    }

    /**
     * Test that without a fuse an overload trips the whole grid: no field, no supply, and units left without control.
     */
    @Test
    void testNoFuse()
    {
        final World world = createWorld("diode", "diode");
        overload(world);

        for (int i = 0; i < own(world).getGrid().size(); i++)
        {
            assertTrue(own(world).getGrid().isTripped(i));
            assertFalse(own(world).getGrid().isPowered(i));
        }
        assertEquals(0, own(world).getSupply());
        assertEquals(0, own(world).getLoad());
        assertEquals(0.0, own(world).getStress(), PRECISION);

        world.update(STEP);

        assertFalse(world.getUnit(0).isControlled());
    }

    /**
     * Test that the section of the Transformer trips too when it draws more than the supply by itself, the one behind
     * the fuse being cut first.
     */
    @Test
    void testCascade()
    {
        final World world = createWorld("fuse", "fuse", UNITS + ROW);
        for (int i = 0; i < UNITS + ROW; i++)
        {
            assertTrue(own(world).order(i, 2.5 + i % ROW, 14.5 + i / ROW));
        }
        world.update(STEP);

        assertTrue(own(world).getGrid().isTripped(RELAY));
        assertFalse(own(world).getGrid().isTripped(TRANSFORMER));

        world.update(STEP);

        assertTrue(own(world).getGrid().isTripped(TRANSFORMER));
        assertEquals(0, own(world).getSupply());
    }

    /**
     * Test that a section stays in the dark for its time, whatever the player does, and until the reset.
     */
    @Test
    void testDark()
    {
        final World world = createWorld("fuse", "fuse");
        overload(world);
        final Breaker breaker = own(world).getBreaker();

        assertEquals(Breaker.DARK_TIME, breaker.getDark(), PRECISION);
        assertFalse(breaker.isReady());

        play(world, Breaker.DARK_TIME / 2.0);

        assertEquals(Breaker.DARK_TIME / 2.0, breaker.getDark(), PRECISION);
        assertFalse(own(world).reset());
        assertTrue(own(world).getGrid().isTripped(MAKER));

        play(world, Breaker.DARK_TIME / 2.0 + STEP);

        assertTrue(breaker.isReady());
        assertTrue(own(world).getGrid().isTripped(MAKER));
        assertTrue(own(world).reset());
        assertFalse(breaker.isTripped());
        assertFalse(own(world).reset());
    }

    /**
     * Test that after the reset the components start one after the other, in the order they were built, each with its
     * peak of current, and that what the section fed starts with it.
     */
    @Test
    void testStages()
    {
        final World world = createWorld("fuse", "fuse");
        final PowerGrid grid = own(world).getGrid();
        final Breaker breaker = own(world).getBreaker();
        breaker.add(MAKER);
        overload(world);
        play(world, Breaker.DARK_TIME + 3.0);
        final int rest = own(world).getLoad();

        assertEquals(UNITS * UnitKind.SOLDERER.getRestDraw(), rest);
        assertTrue(own(world).reset());
        for (final int waiting : new int[] {MAKER, OTHER, RELAY})
        {
            assertTrue(grid.isWaiting(waiting));
            assertFalse(grid.isPowered(waiting));
        }
        assertFalse(grid.isInField(46.0, 9.5));

        world.update(STEP);

        assertTrue(grid.isPowered(OTHER));
        assertTrue(breaker.isStarting(OTHER));
        assertFalse(grid.isPowered(MAKER));
        assertFalse(grid.isPowered(RELAY));
        assertEquals(rest + Breaker.PEAK * ComponentKind.MICROPROCESSOR.getDraw(), own(world).getLoad());

        play(world, Breaker.STAGE_TIME + STEP);

        assertTrue(breaker.isStarting(RELAY));
        assertTrue(grid.isInField(46.0, 9.5));
        assertEquals(rest + Breaker.PEAK * ComponentKind.RELAY.getDraw(), own(world).getLoad());

        play(world, Breaker.STAGE_TIME + STEP);

        assertTrue(breaker.isStarting(MAKER));

        play(world, Breaker.STAGE_TIME + STEP);

        assertFalse(breaker.isStarting(MAKER));
        assertTrue(grid.isPowered(MAKER));
        assertEquals(rest + ComponentKind.RELAY.getDraw(), own(world).getLoad());
        assertFalse(breaker.isTripped());
    }

    /**
     * Test that the whole grid starts again from its Transformer, which gives its current and its field at once.
     */
    @Test
    void testWholeGrid()
    {
        final World world = createWorld("diode", "diode");
        overload(world);
        play(world, Breaker.DARK_TIME + STEP);

        assertTrue(own(world).reset());
        assertTrue(own(world).getGrid().isPowered(TRANSFORMER));
        assertTrue(own(world).getGrid().isWaiting(GATE));

        world.update(STEP);

        assertEquals(ComponentKind.TRANSFORMER.getSupply(), own(world).getSupply());
        assertTrue(world.getUnit(0).isControlled());

        play(world, 6.0 * Breaker.STAGE_TIME);

        for (int i = 0; i < own(world).getGrid().size(); i++)
        {
            assertTrue(own(world).getGrid().isPowered(i));
        }
    }

    /**
     * Test that the peak of a start trips the section again when the units draw too much meanwhile.
     */
    @Test
    void testTripsAgain()
    {
        final World world = createWorld("fuse", "fuse");
        overload(world);
        play(world, Breaker.DARK_TIME + 3.0);
        for (int i = 0; i < UNITS; i++)
        {
            assertTrue(own(world).order(i, 2.5 + i % ROW, 4.5 - i / ROW));
        }

        assertTrue(own(world).reset());

        world.update(STEP);

        assertTrue(own(world).getGrid().isTripped(MAKER));
        assertFalse(own(world).getGrid().isWaiting(OTHER));
        assertTrue(own(world).getGrid().isPowered(TRANSFORMER));
    }

    /**
     * Test that an overload damages the components of its section only, and never destroys one.
     */
    @Test
    void testDamage()
    {
        final World world = createWorld("fuse", "fuse");
        final Breaker breaker = own(world).getBreaker();
        final int section = own(world).getGrid().getSection(MAKER);

        assertEquals(1.0, breaker.getLife(MAKER), PRECISION);

        breaker.trip(section);

        assertEquals(1.0 - 1.0 / Breaker.DAMAGE, breaker.getLife(MAKER), PRECISION);
        assertEquals(1.0 - 1.0 / Breaker.DAMAGE, breaker.getLife(OTHER), PRECISION);
        assertEquals(1.0, breaker.getLife(TRANSFORMER), PRECISION);
        assertEquals(1.0, breaker.getLife(RELAY), PRECISION);

        for (int i = 0; i < 2 * Breaker.DAMAGE; i++)
        {
            breaker.trip(section);
        }

        assertEquals(1.0 / Breaker.DAMAGE, breaker.getLife(MAKER), PRECISION);

        breaker.add(MAKER);

        assertEquals(1.0, breaker.getLife(MAKER), PRECISION);
    }

    /**
     * Test that the same orders at the same steps give the same overload and the same restart.
     */
    @Test
    void testSame()
    {
        final World first = createWorld("fuse", "diode");
        final World second = createWorld("fuse", "diode");
        overload(first);
        overload(second);
        for (int i = 0; i < 12 * Game.RATE; i++)
        {
            first.update(STEP);
            second.update(STEP);

            assertEquals(own(first).reset(), own(second).reset());
            assertEquals(own(first).getLoad(), own(second).getLoad());
            assertEquals(own(first).getGrid().getChanges(), own(second).getGrid().getChanges());
        }
        assertFalse(own(first).getBreaker().isTripped());
    }
}
