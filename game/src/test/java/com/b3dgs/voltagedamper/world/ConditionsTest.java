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

import com.b3dgs.voltagedamper.Game;
import com.b3dgs.voltagedamper.board.Ambience;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.FootprintSize;
import com.b3dgs.voltagedamper.board.Placement;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.board.Source;
import com.b3dgs.voltagedamper.board.Trace;
import com.b3dgs.voltagedamper.board.UnitStart;
import com.b3dgs.voltagedamper.board.Zone;
import com.b3dgs.voltagedamper.climate.Climate;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.Boost;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;
import com.b3dgs.voltagedamper.roster.Upgrade;

/**
 * Test what the heat, the humidity and the light change in a match, and the components that act on them or on the
 * current: {@link Conditions}, {@link Reserves}, {@link Overclock} and {@link Industry}.
 */
final class ConditionsTest
{
    /** Precision of a share. */
    private static final double PRECISION = 1.0E-6;
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / Game.RATE;
    /** The Transformer. */
    private static final int TRANSFORMER = 0;
    /** The first of the medium footprints, in a row 3 cells apart. */
    private static final int MEDIUM = 1;
    /** How many of them. */
    private static final int MEDIUMS = 4;
    /** The first of the small footprints, in a row 4 cells apart. */
    private static final int SMALL = MEDIUM + MEDIUMS;
    /** How many of them. */
    private static final int SMALLS = 3;
    /** A large footprint. */
    private static final int LARGE = SMALL + SMALLS;
    /** A small footprint no trace joins, in the humid zone. */
    private static final int ALONE = LARGE + 1;

    /** The match. */
    private final World world = createWorld();
    /** What the player has. */
    private final Colony colony = world.getColony(Side.PLAYER);
    /** Its grid. */
    private final PowerGrid grid = colony.getGrid();

    /**
     * Create the match: a Transformer that every other footprint but one is joined to, the medium ones in a humid zone,
     * a window far from the field, and a unit in each of them.
     * 
     * @return The match.
     */
    private static World createWorld()
    {
        final List<Footprint> footprints = new ArrayList<>();
        final List<Trace> traces = new ArrayList<>();
        final Footprint transformer = new Footprint("T", 2, 8, FootprintSize.LARGE, false);
        footprints.add(transformer);
        for (int i = 0; i < MEDIUMS; i++)
        {
            footprints.add(new Footprint("M" + i, 8 + 3 * i, 13, FootprintSize.MEDIUM, false));
        }
        for (int i = 0; i < SMALLS; i++)
        {
            footprints.add(new Footprint("S" + i, 8 + 4 * i, 9, FootprintSize.SMALL, false));
        }
        footprints.add(new Footprint("L", 8, 3, FootprintSize.LARGE, false));
        traces.add(new Trace(0.3, new double[] {1.0, 10.0, 2.5, 10.0}));
        for (int i = 1; i < footprints.size(); i++)
        {
            traces.add(new Trace(0.3,
                                 new double[] {4.0, 10.0, footprints.get(i).getCenterX(),
                                               footprints.get(i).getCenterY()}));
        }
        footprints.add(new Footprint("A", 16, 17, FootprintSize.SMALL, false));
        return new World(new Board("test",
                                   60,
                                   20,
                                   footprints,
                                   traces,
                                   List.of(new Placement(transformer, "transformer", Side.PLAYER, 0)),
                                   List.of(new Source("S", 1.0, 10.0)),
                                   List.of(new UnitStart("static", Side.PLAYER, 40, 10),
                                           new UnitStart("static", Side.PLAYER, 50, 10)),
                                   new Ambience(List.of(new Zone(14.0, 15.0, 8.0)), List.of(new Zone(40.5, 10.5, 2.0)))));
    }

    /**
     * Create the test.
     */
    ConditionsTest()
    {
        super();
    }

    /**
     * Play the match.
     * 
     * @param seconds The time to play.
     */
    private void play(double seconds)
    {
        final long steps = Math.round(seconds * Game.RATE);
        for (long i = 0; i < steps; i++)
        {
            world.update(STEP);
        }
    }

    /**
     * Get the temperature of a footprint.
     * 
     * @param footprint Its rank.
     * @return The temperature in degrees.
     */
    private double getTemperature(int footprint)
    {
        return world.getClimate().getTemperature(grid.getFootprint(footprint));
    }

    /**
     * Test that a Resistor heats, wears what is near but not itself, and dries a humid footprint, which has its whole
     * voltage again.
     */
    @Test
    void testResistor()
    {
        colony.place(MEDIUM, ComponentKind.TRANSISTOR);
        colony.lose(MEDIUM);
        colony.place(SMALL, ComponentKind.RESISTOR);
        play(60.0);

        assertTrue(getTemperature(SMALL) > Climate.HOT);
        assertEquals(1.0, colony.getBreaker().getLife(SMALL), PRECISION);
        assertFalse(world.getClimate().isHumid(grid.getFootprint(MEDIUM)));
        assertFalse(grid.isDamp(MEDIUM));
        assertTrue(grid.isDamp(MEDIUM + MEDIUMS - 1));
    }

    /**
     * Test that the heat wears a component but never takes its last tenth, and that a Thermistor withstands it.
     */
    @Test
    void testWear()
    {
        colony.place(SMALL, ComponentKind.LED);
        colony.place(SMALL + 2, ComponentKind.THERMISTOR);
        final double life = colony.getBreaker().getLife(SMALL);
        for (int i = 0; i < 600; i++)
        {
            world.getClimate().warm(grid.getFootprint(SMALL), 0, 300.0);
            world.getClimate().warm(grid.getFootprint(SMALL + 2), 0, 300.0);
            play(0.5);
        }

        assertTrue(colony.getBreaker().getLife(SMALL) < life);
        assertEquals(1.0 / Breaker.DAMAGE, colony.getBreaker().getLife(SMALL), PRECISION);
        assertEquals(1.0, colony.getBreaker().getLife(SMALL + 2), PRECISION);
    }

    /**
     * Test that the humidity wears a component without power only.
     */
    @Test
    void testCorrosion()
    {
        colony.place(ALONE, ComponentKind.FUSE);
        colony.place(MEDIUM, ComponentKind.CAPACITOR);
        play(100.0);

        assertEquals(1.0 - 100.0 * Conditions.CORROSION, colony.getBreaker().getLife(ALONE), 0.02);
        assertEquals(1.0, colony.getBreaker().getLife(MEDIUM), PRECISION);
        assertEquals(1.0 - PowerGrid.DAMP, grid.getVoltage(MEDIUM), PRECISION);
    }

    /**
     * Test that a Thermopile turns the heat around it into current, within a limit, and takes some of it.
     */
    @Test
    void testThermopile()
    {
        final int supply = ComponentKind.TRANSFORMER.getSupply();
        colony.place(MEDIUM, ComponentKind.THERMOPILE);
        play(1.0);

        assertEquals(supply, colony.getSupply());

        world.getClimate().warm(grid.getFootprint(MEDIUM), 0, 4_000.0);
        play(2.0 * Climate.BEAT);

        assertEquals(supply + Conditions.MOST, colony.getSupply());

        play(120.0);

        assertEquals(supply, colony.getSupply());
    }

    /**
     * Draw more current than the Transformer gives.
     */
    private void overload()
    {
        for (int i = 1; i < MEDIUMS; i++)
        {
            colony.place(MEDIUM + i, ComponentKind.COIL);
        }
        colony.place(SMALL, ComponentKind.RESISTOR);
        colony.place(SMALL + 1, ComponentKind.RESISTOR);
    }

    /**
     * Test that a charged capacitor covers an overload for a time, longer for a Supercapacitor, and nothing once empty.
     */
    @Test
    void testReserves()
    {
        overload();
        play(STEP);

        assertTrue(colony.getBreaker().isTripped());

        double last = 0.0;
        for (final ComponentKind kind : List.of(ComponentKind.CAPACITOR, ComponentKind.SUPERCAPACITOR))
        {
            final ConditionsTest test = new ConditionsTest();
            test.colony.place(MEDIUM, kind);

            assertEquals(0.0, test.colony.getReserves().getLevel(MEDIUM), PRECISION);

            test.play(30.0);

            assertEquals(1.0, test.colony.getReserves().getLevel(MEDIUM), PRECISION);

            test.overload();
            double time = 0.0;
            while (!test.colony.getBreaker().isTripped() && time < 60.0)
            {
                test.play(STEP);
                time += STEP;
            }

            assertTrue(time > last + 1.0 && time < 60.0, kind + " " + time);
            assertTrue(test.colony.getReserves().getLevel(MEDIUM) < 0.1);
            last = time;
        }
    }

    /**
     * Get the time a Microprocessor takes for a unit.
     * 
     * @param crystal <code>true</code> with a Crystal near.
     * @param boosted <code>true</code> to overclock it at the start.
     * @return The time in seconds.
     */
    private static double make(boolean crystal, boolean boosted)
    {
        final ConditionsTest test = new ConditionsTest();
        test.colony.place(LARGE, ComponentKind.MICROPROCESSOR);
        if (crystal)
        {
            test.grid.place(SMALL, ComponentKind.CRYSTAL);
        }

        assertFalse(test.colony.overclock(LARGE));
        assertTrue(test.colony.make(LARGE, UnitKind.SOLDERER));
        assertEquals(boosted, boosted && test.colony.overclock(LARGE));

        final int units = test.world.getUnitCount();
        double time = 0.0;
        while (test.world.getUnitCount() == units)
        {
            test.play(STEP);
            time += STEP;
        }
        return time;
    }

    /**
     * Test the overclock: faster for its time, more with a Crystal near, for more current, then a wait.
     */
    @Test
    void testOverclock()
    {
        final double time = UnitKind.SOLDERER.getTime();
        final double boost = Boost.OVERCLOCK.getTime();

        assertEquals(time, make(false, false), 2.0 * STEP);
        assertEquals(Math.max(time / Overclock.FASTER, time - boost), make(false, true), 2.0 * STEP);
        assertTrue(make(true, true) < make(false, true));
        assertEquals(time, make(true, false), 2.0 * STEP);

        colony.place(LARGE, ComponentKind.MICROPROCESSOR);

        assertTrue(colony.make(LARGE, UnitKind.SOLDERER));
        assertTrue(colony.make(LARGE, UnitKind.SOLDERER));

        play(STEP);
        final int load = colony.getLoad();

        assertTrue(colony.overclock(LARGE));
        assertFalse(colony.overclock(LARGE));
        assertTrue(colony.getOverclock().isRunning(LARGE));

        play(STEP);

        assertEquals(load + ComponentKind.MICROPROCESSOR.getDraw(), colony.getLoad());

        play(boost);

        assertFalse(colony.getOverclock().isRunning(LARGE));
        assertFalse(colony.getOverclock().isReady(LARGE));

        play(Overclock.WAIT_TIME);

        assertTrue(colony.getOverclock().isReady(LARGE));
    }

    /**
     * Test that a Coil weakens the arcs around it by a third.
     */
    @Test
    void testCoil()
    {
        assertEquals(9, colony.shield(9.0, 15.0, 9));

        colony.place(MEDIUM, ComponentKind.COIL);

        assertEquals(6, colony.shield(9.0, 15.0, 9));
        assertEquals(9, colony.shield(40.0, 15.0, 9));
    }

    /**
     * Test that an arc on a humid footprint hurts the humid ones near it too, unless a Resistor is near.
     */
    @Test
    void testShortCircuit()
    {
        final Breaker breaker = colony.getBreaker();
        colony.place(MEDIUM, ComponentKind.CAPACITOR);
        colony.place(MEDIUM + 1, ComponentKind.CAPACITOR);
        colony.place(SMALL + 2, ComponentKind.RELAY);
        colony.strike(SMALL + 2, 20);

        assertEquals(1.0, breaker.getLife(MEDIUM), PRECISION);

        colony.strike(MEDIUM, 20);
        final int life = ComponentKind.CAPACITOR.getLife();

        assertEquals(1.0 - 20.0 / life, breaker.getLife(MEDIUM), PRECISION);
        assertEquals(1.0 - 10.0 / life, breaker.getLife(MEDIUM + 1), PRECISION);

        colony.place(SMALL, ComponentKind.RESISTOR);
        colony.strike(MEDIUM, 20);

        assertEquals(1.0 - 40.0 / life, breaker.getLife(MEDIUM), PRECISION);
        assertEquals(1.0 - 10.0 / life, breaker.getLife(MEDIUM + 1), PRECISION);
    }

    /**
     * Test that the Chipset makes the units charge in the light, once for the match, and that a LED lights its place.
     */
    @Test
    void testLight()
    {
        colony.place(SMALL, ComponentKind.LED);
        colony.place(LARGE, ComponentKind.CHIPSET);

        assertEquals(List.of(Upgrade.PHOTOCELLS), colony.getChoices(LARGE));
        assertFalse(colony.make(LARGE, UnitKind.SOLDERER));
        assertTrue(colony.make(LARGE, Upgrade.PHOTOCELLS));
        assertEquals(List.of(Boost.OVERCLOCK), colony.getChoices(LARGE));
        assertFalse(colony.make(LARGE, Upgrade.PHOTOCELLS));

        play(Upgrade.PHOTOCELLS.getTime() / 2.0);

        assertFalse(colony.hasUpgrade(Upgrade.PHOTOCELLS));
        assertTrue(world.getClimate().isLit(grid.getX(SMALL), grid.getY(SMALL) + 2.0));

        play(Upgrade.PHOTOCELLS.getTime() / 2.0 + STEP);

        assertTrue(colony.hasUpgrade(Upgrade.PHOTOCELLS));
        assertEquals(List.of(), colony.getChoices(LARGE));

        play(60.0);

        assertFalse(world.getUnit(0).isDormant());
        assertTrue(world.getUnit(1).isDormant());
    }

    /**
     * Test that the same orders in two matches give the same climate.
     */
    @Test
    void testSame()
    {
        final ConditionsTest other = new ConditionsTest();
        for (final ConditionsTest test : List.of(this, other))
        {
            test.colony.place(SMALL, ComponentKind.RESISTOR);
            test.colony.place(MEDIUM, ComponentKind.THERMOPILE);
            test.play(20.0);
        }

        assertEquals(getTemperature(MEDIUM), other.getTemperature(MEDIUM));
        assertEquals(colony.getSupply(), other.colony.getSupply());
        assertEquals(1.0, grid.getVoltage(TRANSFORMER), PRECISION);
    }
}
