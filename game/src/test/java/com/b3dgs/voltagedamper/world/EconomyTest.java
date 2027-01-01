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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.voltagedamper.Game;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.FootprintSize;
import com.b3dgs.voltagedamper.board.Placement;
import com.b3dgs.voltagedamper.board.Source;
import com.b3dgs.voltagedamper.board.Trace;
import com.b3dgs.voltagedamper.board.UnitStart;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.Buildable;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;

/**
 * Test the copper, the building, the making of units and the current of {@link World}.
 */
final class EconomyTest
{
    /** Precision of a time. */
    private static final double PRECISION = 1.0E-6;
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / Game.RATE;
    /** The Transformer of the player, whose field ends at 19 cells. */
    private static final int TRANSFORMER = 0;
    /** An empty small footprint in the field, joined to the Transformer. */
    private static final int SMALL = 1;
    /** A chip with little copper in the field. */
    private static final int CHIP = 2;
    /** An empty large footprint out of the field, joined to the second source only. */
    private static final int FAR = 3;
    /** An empty small footprint no trace joins. */
    private static final int ALONE = 4;
    /** An empty medium footprint, joined to the Transformer. */
    private static final int MEDIUM = 5;
    /** The Microprocessor of the player, in the field. */
    private static final int MAKER = 6;
    /** The rank of the first Solderer. */
    private static final int SOLDERER = 0;
    /** The rank of the second Solderer. */
    private static final int OTHER = 1;
    /** The rank of the Smelter. */
    private static final int SMELTER = 2;
    /** The copper of the chip. */
    private static final int COPPER = 2 * World.EXTRACTED + 1;

    /** The match. */
    private final World world = new World(createBoard());

    /**
     * Create the board of the test.
     * 
     * @return The board.
     */
    private static Board createBoard()
    {
        final Footprint transformer = new Footprint("T", 2, 8, FootprintSize.LARGE, false);
        final Footprint small = new Footprint("D", 12, 9, FootprintSize.SMALL, false);
        final Footprint chip = new Footprint("U", 10, 14, FootprintSize.LARGE, false);
        final Footprint far = new Footprint("T2", 40, 8, FootprintSize.LARGE, false);
        final Footprint alone = new Footprint("D2", 9, 4, FootprintSize.SMALL, false);
        final Footprint medium = new Footprint("C", 6, 2, FootprintSize.MEDIUM, false);
        final Footprint maker = new Footprint("U2", 2, 14, FootprintSize.LARGE, false);
        return new Board("test",
                         48,
                         20,
                         List.of(transformer, small, chip, far, alone, medium, maker),
                         List.of(new Trace(0.3, new double[] {1.0, 10.0, 2.5, 10.0}),
                                 new Trace(0.3, new double[] {5.5, 9.5, 12.5, 9.5}),
                                 new Trace(0.3, new double[] {47.0, 10.0, 43.5, 10.0}),
                                 new Trace(0.3, new double[] {5.5, 8.5, 6.5, 3.0}),
                                 new Trace(0.3, new double[] {4.0, 11.5, 4.0, 14.5})),
                         List.of(new Placement(transformer, "transformer", true, 0),
                                 new Placement(chip, "microprocessor", false, COPPER),
                                 new Placement(maker, "microprocessor", true, 0)),
                         List.of(new Source("S", 1.0, 10.0), new Source("S2", 47.0, 10.0)),
                         List.of(new UnitStart("solderer", 15, 6),
                                 new UnitStart("solderer", 12, 6),
                                 new UnitStart("smelter", 9, 12)));
    }

    /**
     * Create the test.
     */
    EconomyTest()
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
     * Test where each component can be built: on an empty footprint of its size the grid reaches, a Transformer on a
     * source only.
     */
    @Test
    void testBuildable()
    {
        assertTrue(world.isBuildable(SMALL, ComponentKind.RELAY));
        assertFalse(world.isBuildable(SMALL, ComponentKind.TRANSFORMER));
        assertFalse(world.isBuildable(ALONE, ComponentKind.RELAY));
        assertFalse(world.isBuildable(MEDIUM));
        assertTrue(world.isBuildable(FAR, ComponentKind.TRANSFORMER));
        assertFalse(world.isBuildable(FAR, ComponentKind.MICROPROCESSOR));
        assertFalse(world.isBuildable(CHIP));
        assertFalse(world.isBuildable(TRANSFORMER));
        assertEquals(List.<Buildable>of(ComponentKind.RELAY, ComponentKind.FUSE), world.getChoices(SMALL));
        assertEquals(List.<Buildable>of(UnitKind.values()), world.getChoices(MAKER));
        assertEquals(List.of(), world.getChoices(CHIP));
    }

    /**
     * Test that a component is paid at once, soldered in its time once its Solderer is beside it, then powered.
     */
    @Test
    void testBuild()
    {
        assertTrue(world.build(SOLDERER, SMALL, ComponentKind.RELAY));
        assertEquals(World.START_COPPER - ComponentKind.RELAY.getCost(), world.getCopper());
        assertEquals(ComponentKind.RELAY, world.getSite(SMALL).getKind());
        assertFalse(world.build(OTHER, SMALL, ComponentKind.RELAY));
        assertTrue(world.getGrid().isEmpty(SMALL));

        final Unit unit = world.getUnit(SOLDERER);
        while (unit.isMoving())
        {
            world.update(STEP);
        }

        assertEquals(STEP / ComponentKind.RELAY.getTime(), world.getSite(SMALL).getProgress(), PRECISION);
        assertTrue(unit.isWorking());

        play(ComponentKind.RELAY.getTime() - 3.0 * STEP);

        assertNotNull(world.getSite(SMALL));

        play(3.0 * STEP);

        assertNull(world.getSite(SMALL));
        assertEquals(ComponentKind.RELAY, world.getGrid().getKind(SMALL));
        assertTrue(world.getGrid().isPowered(SMALL));
        assertTrue(world.getGrid().isInField(18.0, 9.5));

        play(2.0 * STEP);

        assertFalse(unit.isWorking());
        assertEquals(Unit.NONE, unit.getTarget());
    }

    /**
     * Test that two Solderers on a component halve its time.
     */
    @Test
    void testBuildTogether()
    {
        assertTrue(world.build(SOLDERER, SMALL, ComponentKind.RELAY));
        assertTrue(world.hasWork(OTHER, SMALL));
        assertFalse(world.hasWork(SMELTER, SMALL));
        assertTrue(world.work(OTHER, SMALL));
        while (!world.getUnit(SOLDERER).isWorking() || !world.getUnit(OTHER).isWorking())
        {
            world.update(STEP);
        }
        final double done = world.getSite(SMALL).getProgress();
        play(0.5);

        assertEquals(done + 1.0 / ComponentKind.RELAY.getTime(), world.getSite(SMALL).getProgress(), PRECISION);
    }

    /**
     * Test that without a Solderer selected, the nearest one without work goes.
     */
    @Test
    void testNearestSolderer()
    {
        assertTrue(world.build(SMELTER, SMALL, ComponentKind.RELAY));
        assertEquals(SMALL, world.getUnit(OTHER).getTarget());
        assertEquals(Unit.NONE, world.getUnit(SOLDERER).getTarget());

        play(10.0);
        world.getGrid().remove(SMALL);
        assertTrue(world.order(OTHER, 4.0, 1.0));

        assertTrue(world.build(World.NONE, SMALL, ComponentKind.RELAY));
        assertEquals(SMALL, world.getUnit(SOLDERER).getTarget());
    }

    /**
     * Test that a component is given up and its copper given back when its Solderer leaves before any work, and waits
     * for another one once some work was done.
     */
    @Test
    void testLeftWork()
    {
        assertTrue(world.build(SOLDERER, SMALL, ComponentKind.RELAY));
        assertTrue(world.work(OTHER, SMALL));
        assertTrue(world.order(SOLDERER, 15.0, 6.0));
        assertNotNull(world.getSite(SMALL));
        assertTrue(world.order(OTHER, 12.0, 6.0));
        assertNull(world.getSite(SMALL));
        assertEquals(World.START_COPPER, world.getCopper());

        assertTrue(world.build(SOLDERER, SMALL, ComponentKind.RELAY));
        play(2.0);
        final double done = world.getSite(SMALL).getProgress();

        assertTrue(done > 0.0);
        assertTrue(world.order(SOLDERER, 15.0, 6.0));

        play(2.0);

        assertEquals(done, world.getSite(SMALL).getProgress(), PRECISION);
        assertEquals(World.START_COPPER - ComponentKind.RELAY.getCost(), world.getCopper());
        assertTrue(world.work(OTHER, SMALL));

        play(5.0);

        assertEquals(ComponentKind.RELAY, world.getGrid().getKind(SMALL));
    }

    /**
     * Test what is refused and costs nothing: too little copper, no Solderer that obeys.
     */
    @Test
    void testRefused()
    {
        assertFalse(world.build(SOLDERER, FAR, ComponentKind.TRANSFORMER));
        assertNull(world.getSite(FAR));
        assertEquals(World.START_COPPER, world.getCopper());

        assertTrue(world.order(SOLDERER, 30.0, 6.0));
        assertTrue(world.order(OTHER, 30.0, 8.0));
        play(6.0);

        assertFalse(world.build(SOLDERER, SMALL, ComponentKind.RELAY));
        assertNull(world.getSite(SMALL));
        assertEquals(World.START_COPPER, world.getCopper());
    }

    /**
     * Test that the Smelter extracts copper by beats until the chip has no more, and only in a field of power.
     */
    @Test
    void testExtract()
    {
        assertTrue(world.hasWork(SMELTER, CHIP));
        assertFalse(world.hasWork(SOLDERER, CHIP));
        assertTrue(world.work(SMELTER, CHIP));
        final Unit unit = world.getUnit(SMELTER);
        while (!unit.isWorking())
        {
            world.update(STEP);
        }
        play(World.EXTRACT_TIME);

        assertEquals(COPPER - World.EXTRACTED, world.getDeposit(CHIP));
        assertEquals(World.START_COPPER + World.EXTRACTED, world.getCopper());

        world.getGrid().remove(TRANSFORMER);
        play(2.0);

        assertFalse(unit.isWorking());
        assertEquals(COPPER - World.EXTRACTED, world.getDeposit(CHIP));

        world.getGrid().place(TRANSFORMER, ComponentKind.TRANSFORMER);
        play(2.0);

        assertEquals(0, world.getDeposit(CHIP));
        assertEquals(World.START_COPPER + COPPER, world.getCopper());
        assertFalse(unit.isWorking());
        assertEquals(Unit.NONE, unit.getTarget());
        assertFalse(world.work(SMELTER, CHIP));
    }

    /**
     * Test that a Microprocessor makes the units one after the other, paid when ordered, which come out beside it in
     * the field, and that it waits without power.
     */
    @Test
    void testMake()
    {
        assertTrue(world.make(MAKER, UnitKind.SMELTER));
        assertTrue(world.make(MAKER, UnitKind.SOLDERER));
        final int left = World.START_COPPER - UnitKind.SMELTER.getCost() - UnitKind.SOLDERER.getCost();
        assertEquals(left, world.getCopper());
        assertFalse(world.make(MAKER, UnitKind.SOLDERER));
        assertFalse(world.make(CHIP, UnitKind.SOLDERER));
        final Workshop workshop = world.getWorkshop(MAKER);
        assertEquals(2, workshop.getCount());
        assertEquals(UnitKind.SMELTER, workshop.getCurrent());

        world.getGrid().remove(TRANSFORMER);
        play(2.0);

        assertEquals(0.0, workshop.getProgress(), PRECISION);
        assertFalse(world.make(MAKER, UnitKind.SOLDERER));

        world.getGrid().place(TRANSFORMER, ComponentKind.TRANSFORMER);
        play(UnitKind.SMELTER.getTime() / 2.0);

        assertEquals(0.5, workshop.getProgress(), PRECISION);

        play(UnitKind.SMELTER.getTime() / 2.0 + UnitKind.SOLDERER.getTime() + 0.1);

        assertEquals(0, workshop.getCount());
        assertNull(workshop.getCurrent());
        assertEquals(0.0, workshop.getProgress(), PRECISION);
        assertEquals(5, world.getUnitCount());
        assertEquals(UnitKind.SMELTER, world.getUnit(3).getKind());
        assertEquals(UnitKind.SOLDERER, world.getUnit(4).getKind());
        assertTrue(world.getUnit(3).isControlled());
        assertTrue(world.getGrid().getFootprint(MAKER).contains(world.getUnit(3).getX(), world.getUnit(3).getY(), 1.0));
        assertEquals(PowerGrid.NONE, world.getGrid().find(world.getUnit(3).getX(), world.getUnit(3).getY(), 0.0));
        assertTrue(world.getUnit(3).getX() != world.getUnit(4).getX()
                   || world.getUnit(3).getY() != world.getUnit(4).getY());
    }

    /**
     * Test the current: the supply of the Transformer, the draw of what works, of the relays, and of the units in the
     * field, less at rest.
     */
    @Test
    void testCurrent()
    {
        final int rest = 2 * UnitKind.SOLDERER.getRestDraw() + UnitKind.SMELTER.getRestDraw();

        assertEquals(ComponentKind.TRANSFORMER.getSupply(), world.getSupply());
        assertEquals(rest, world.getLoad());

        assertTrue(world.order(SOLDERER, 30.0, 6.0));
        world.update(STEP);

        assertEquals(rest - UnitKind.SOLDERER.getRestDraw() + UnitKind.SOLDERER.getDraw(), world.getLoad());

        play(6.0);

        assertEquals(rest - UnitKind.SOLDERER.getRestDraw(), world.getLoad());

        world.getGrid().place(SMALL, ComponentKind.RELAY);
        assertTrue(world.make(MAKER, UnitKind.SOLDERER));
        world.update(STEP);

        assertEquals(rest
                     - UnitKind.SOLDERER.getRestDraw()
                     + ComponentKind.RELAY.getDraw()
                     + ComponentKind.MICROPROCESSOR.getDraw(),
                     world.getLoad());

        world.getGrid().remove(TRANSFORMER);
        world.update(STEP);

        assertEquals(0, world.getSupply());
        assertEquals(0, world.getLoad());
    }

    /**
     * Test that a Solderer works out of the field on its charge, and leaves its work when it goes dormant.
     */
    @Test
    void testBuildOutOfField()
    {
        world.getGrid().remove(TRANSFORMER);
        play(18.0);
        world.getGrid().place(TRANSFORMER, ComponentKind.TRANSFORMER);
        assertTrue(world.build(SOLDERER, SMALL, ComponentKind.RELAY));
        world.getGrid().remove(TRANSFORMER);
        play(4.0);

        assertTrue(world.getUnit(SOLDERER).isDormant());
        assertEquals(Unit.NONE, world.getUnit(SOLDERER).getTarget());
        assertNotNull(world.getSite(SMALL));

        world.getGrid().place(TRANSFORMER, ComponentKind.TRANSFORMER);
        assertTrue(world.work(SOLDERER, SMALL));
        play(4.0);

        assertTrue(world.getGrid().isPowered(SMALL));
    }
}
