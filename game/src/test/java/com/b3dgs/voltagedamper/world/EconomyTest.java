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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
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
import com.b3dgs.voltagedamper.roster.Boost;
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
    /** What the player has. */
    private final Colony colony = world.getColony(Side.PLAYER);

    /**
     * Create the board of the test. A spare Transformer without current keeps the match going when the other one is taken
     * away.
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
        final Footprint spare = new Footprint("T3", 40, 14, FootprintSize.LARGE, false);
        return new Board("test",
                         48,
                         20,
                         List.of(transformer, small, chip, far, alone, medium, maker, spare),
                         List.of(new Trace(0.3, new double[] {1.0, 10.0, 2.5, 10.0}),
                                 new Trace(0.3, new double[] {5.5, 9.5, 12.5, 9.5}),
                                 new Trace(0.3, new double[] {47.0, 10.0, 43.5, 10.0}),
                                 new Trace(0.3, new double[] {5.5, 8.5, 6.5, 3.0}),
                                 new Trace(0.3, new double[] {4.0, 11.5, 4.0, 14.5})),
                         List.of(new Placement(transformer, "transformer", Side.PLAYER, 0),
                                 new Placement(chip, "microprocessor", null, COPPER),
                                 new Placement(maker, "microprocessor", Side.PLAYER, 0),
                                 new Placement(spare, "transformer", Side.PLAYER, 0)),
                         List.of(new Source("S", 1.0, 10.0), new Source("S2", 47.0, 10.0)),
                         List.of(new UnitStart("solderer", Side.PLAYER, 15, 6),
                                 new UnitStart("solderer", Side.PLAYER, 12, 6),
                                 new UnitStart("smelter", Side.PLAYER, 9, 12)));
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
        assertTrue(colony.isBuildable(SMALL, ComponentKind.RELAY));
        assertFalse(colony.isBuildable(SMALL, ComponentKind.TRANSFORMER));
        assertFalse(colony.isBuildable(ALONE, ComponentKind.RELAY));
        assertTrue(colony.isBuildable(MEDIUM, ComponentKind.SPARK_GAP));
        assertFalse(colony.isBuildable(MEDIUM, ComponentKind.RELAY));
        assertTrue(colony.isBuildable(FAR, ComponentKind.TRANSFORMER));
        assertFalse(colony.isBuildable(FAR, ComponentKind.MICROPROCESSOR));
        assertFalse(colony.isBuildable(CHIP));
        assertFalse(colony.isBuildable(TRANSFORMER));
        assertEquals(List.<Buildable>of(ComponentKind.RELAY,
                                        ComponentKind.FUSE,
                                        ComponentKind.RESISTOR,
                                        ComponentKind.THERMISTOR,
                                        ComponentKind.LED,
                                        ComponentKind.CRYSTAL),
                     colony.getChoices(SMALL));
        final List<Buildable> orders = new ArrayList<>(List.of(UnitKind.values()));
        orders.add(Boost.OVERCLOCK);
        assertEquals(orders, colony.getChoices(MAKER));
        assertEquals(List.of(), colony.getChoices(CHIP));
    }

    /**
     * Test that a component is paid at once, soldered in its time once its Solderer is beside it, then powered.
     */
    @Test
    void testBuild()
    {
        assertTrue(colony.build(SOLDERER, SMALL, ComponentKind.RELAY));
        assertEquals(Colony.START_COPPER - ComponentKind.RELAY.getCost(), colony.getCopper());
        assertEquals(ComponentKind.RELAY, world.getSite(SMALL).getKind());
        assertFalse(colony.build(OTHER, SMALL, ComponentKind.RELAY));
        assertTrue(colony.getGrid().isEmpty(SMALL));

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
        assertEquals(ComponentKind.RELAY, colony.getGrid().getKind(SMALL));
        assertTrue(colony.getGrid().isPowered(SMALL));
        assertTrue(colony.getGrid().isInField(18.0, 9.5));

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
        assertTrue(colony.build(SOLDERER, SMALL, ComponentKind.RELAY));
        assertTrue(colony.hasWork(OTHER, SMALL));
        assertFalse(colony.hasWork(SMELTER, SMALL));
        assertTrue(colony.work(OTHER, SMALL));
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
        assertTrue(colony.build(SMELTER, SMALL, ComponentKind.RELAY));
        assertEquals(SMALL, world.getUnit(OTHER).getTarget());
        assertEquals(Unit.NONE, world.getUnit(SOLDERER).getTarget());

        play(10.0);
        colony.getGrid().remove(SMALL);
        assertTrue(colony.order(OTHER, 4.0, 1.0));

        assertTrue(colony.build(World.NONE, SMALL, ComponentKind.RELAY));
        assertEquals(SMALL, world.getUnit(SOLDERER).getTarget());
    }

    /**
     * Test that a component is given up and its copper given back when its Solderer leaves before any work, and waits
     * for another one once some work was done.
     */
    @Test
    void testLeftWork()
    {
        assertTrue(colony.build(SOLDERER, SMALL, ComponentKind.RELAY));
        assertTrue(colony.work(OTHER, SMALL));
        assertTrue(colony.order(SOLDERER, 15.0, 6.0));
        assertNotNull(world.getSite(SMALL));
        assertTrue(colony.order(OTHER, 12.0, 6.0));
        assertNull(world.getSite(SMALL));
        assertEquals(Colony.START_COPPER, colony.getCopper());

        assertTrue(colony.build(SOLDERER, SMALL, ComponentKind.RELAY));
        play(2.0);
        final double done = world.getSite(SMALL).getProgress();

        assertTrue(done > 0.0);
        assertTrue(colony.order(SOLDERER, 15.0, 6.0));

        play(2.0);

        assertEquals(done, world.getSite(SMALL).getProgress(), PRECISION);
        assertEquals(Colony.START_COPPER - ComponentKind.RELAY.getCost(), colony.getCopper());
        assertTrue(colony.work(OTHER, SMALL));

        play(5.0);

        assertEquals(ComponentKind.RELAY, colony.getGrid().getKind(SMALL));
    }

    /**
     * Test what is refused and costs nothing: too little copper, no Solderer that obeys.
     */
    @Test
    void testRefused()
    {
        assertFalse(colony.build(SOLDERER, FAR, ComponentKind.TRANSFORMER));
        assertNull(world.getSite(FAR));
        assertEquals(Colony.START_COPPER, colony.getCopper());

        assertTrue(colony.order(SOLDERER, 30.0, 6.0));
        assertTrue(colony.order(OTHER, 30.0, 8.0));
        play(6.0);

        assertFalse(colony.build(SOLDERER, SMALL, ComponentKind.RELAY));
        assertNull(world.getSite(SMALL));
        assertEquals(Colony.START_COPPER, colony.getCopper());
    }

    /**
     * Test that the Smelter extracts copper by beats until the chip has no more, and only in a field of power.
     */
    @Test
    void testExtract()
    {
        assertTrue(colony.hasWork(SMELTER, CHIP));
        assertFalse(colony.hasWork(SOLDERER, CHIP));
        assertTrue(colony.work(SMELTER, CHIP));
        final Unit unit = world.getUnit(SMELTER);
        while (!unit.isWorking())
        {
            world.update(STEP);
        }
        play(World.EXTRACT_TIME);

        assertEquals(COPPER - World.EXTRACTED, world.getDeposit(CHIP));
        assertEquals(Colony.START_COPPER + World.EXTRACTED, colony.getCopper());

        colony.getGrid().remove(TRANSFORMER);
        play(2.0);

        assertFalse(unit.isWorking());
        assertEquals(COPPER - World.EXTRACTED, world.getDeposit(CHIP));

        colony.getGrid().place(TRANSFORMER, ComponentKind.TRANSFORMER);
        play(2.0);

        assertEquals(0, world.getDeposit(CHIP));
        assertEquals(Colony.START_COPPER + COPPER, colony.getCopper());
        assertFalse(unit.isWorking());
        assertEquals(Unit.NONE, unit.getTarget());
        assertFalse(colony.work(SMELTER, CHIP));
    }

    /**
     * Test that the order to extract sends the Smelter without work, or the one given, and tells what it brings.
     */
    @Test
    void testExtractOrder()
    {
        assertTrue(colony.isMinable(CHIP));
        assertFalse(colony.isMinable(MAKER));
        assertFalse(colony.isMiner());
        assertEquals(0, colony.getIncome());
        assertEquals(SMELTER, colony.extract(World.NONE, CHIP));
        assertEquals(CHIP, world.getUnit(SMELTER).getTarget());
        assertEquals(World.NONE, colony.extract(World.NONE, CHIP));
        assertEquals(World.NONE, colony.extract(SMELTER, CHIP));

        assertTrue(colony.order(SMELTER, 9.5, 12.5));
        assertEquals(SMELTER, colony.extract(SOLDERER, CHIP));
        while (!world.getUnit(SMELTER).isWorking())
        {
            world.update(STEP);
        }

        assertEquals((int) (World.EXTRACTED / World.EXTRACT_TIME), colony.getIncome());
        assertFalse(colony.isMiner());

        play(World.EXTRACT_TIME);

        assertTrue(colony.isMiner());

        play(2.0);

        assertEquals(0, colony.getIncome());
        assertFalse(colony.isMinable(CHIP));
    }

    /**
     * Test that copper out of the field sends no Smelter.
     */
    @Test
    void testExtractOutOfField()
    {
        colony.getGrid().remove(TRANSFORMER);

        assertFalse(colony.isMinable(CHIP));
        assertEquals(World.NONE, colony.extract(SMELTER, CHIP));
    }

    /**
     * Test that a Smelter stands in the field beside copper the field only reaches in part, even when the shortest way
     * ends out of it.
     */
    @Test
    void testExtractOnEdge()
    {
        final Footprint transformer = new Footprint("T", 2, 8, FootprintSize.LARGE, false);
        final Footprint chip = new Footprint("U", 18, 8, FootprintSize.LARGE, false);
        final Board edge = new Board("edge",
                                     32,
                                     20,
                                     List.of(transformer, chip),
                                     List.of(new Trace(0.3, new double[] {1.0, 10.0, 2.5, 10.0})),
                                     List.of(new Placement(transformer, "transformer", Side.PLAYER, 0),
                                             new Placement(chip, "microprocessor", null, 100)),
                                     List.of(new Source("S", 1.0, 10.0)),
                                     List.of(new UnitStart("smelter", Side.PLAYER, 18, 13),
                                             new UnitStart("smelter", Side.PLAYER, 18, 12),
                                             new UnitStart("solderer", Side.PLAYER, 17, 12)));
        final World match = new World(edge);
        final Colony player = match.getColony(Side.PLAYER);
        assertTrue(player.work(0, 1));
        for (int i = 0; i < 4 * Game.RATE; i++)
        {
            match.update(STEP);
        }

        assertTrue(match.getUnit(0).isWorking());
        assertTrue(match.getUnit(0).isControlled());
    }

    /**
     * Create a match with two chips of copper in the field, the nearest one with little of it, and another one out of it.
     * 
     * @param smelters The places of the Smelters.
     * @return The match.
     */
    private static World createMine(int... smelters)
    {
        final Footprint transformer = new Footprint("T", 2, 8, FootprintSize.LARGE, false);
        final Footprint near = new Footprint("U", 10, 8, FootprintSize.LARGE, false);
        final Footprint next = new Footprint("U2", 2, 2, FootprintSize.LARGE, false);
        final Footprint dark = new Footprint("U3", 40, 8, FootprintSize.LARGE, false);
        final List<UnitStart> units = new ArrayList<>();
        for (int i = 0; i < smelters.length; i += 2)
        {
            units.add(new UnitStart("smelter", Side.PLAYER, smelters[i], smelters[i + 1]));
        }
        return new World(new Board("mine",
                                   48,
                                   20,
                                   List.of(transformer, near, next, dark),
                                   List.of(new Trace(0.3, new double[] {1.0, 10.0, 2.5, 10.0})),
                                   List.of(new Placement(transformer, "transformer", Side.PLAYER, 0),
                                           new Placement(near, "microprocessor", null, COPPER),
                                           new Placement(next, "microprocessor", null, 1000),
                                           new Placement(dark, "microprocessor", null, 1000)),
                                   List.of(new Source("S", 1.0, 10.0)),
                                   units));
    }

    /**
     * Advance a match.
     * 
     * @param match The match.
     * @param seconds The time.
     */
    private static void advance(World match, double seconds)
    {
        for (long i = Math.round(seconds * Game.RATE); i > 0; i--)
        {
            match.update(STEP);
        }
    }

    /**
     * Test that a Smelter waits for an order in the manual mode, and in the automatic one goes to the nearest copper in
     * the field, then to the next one, then waits in the field once there is none.
     */
    @Test
    void testAutomatic()
    {
        final World match = createMine(12, 14);
        final Colony player = match.getColony(Side.PLAYER);
        final Unit smelter = match.getUnit(0);
        advance(match, 2.0);

        assertFalse(match.getProspector(Side.PLAYER).isAutomatic());
        assertEquals(Target.NONE, smelter.getTarget());

        match.getProspector(Side.PLAYER).setAutomatic(true);
        advance(match, STEP);

        assertTrue(match.getProspector(Side.PLAYER).isAutomatic());
        assertEquals(1, smelter.getTarget());

        advance(match, 4.0);

        assertEquals(0, match.getDeposit(1));
        assertEquals(2, smelter.getTarget());

        advance(match, 150.0);

        assertEquals(0, match.getDeposit(2));
        assertEquals(1000, match.getDeposit(3));
        assertEquals(Colony.START_COPPER + COPPER + 1000, player.getCopper());
        assertEquals(Target.NONE, smelter.getTarget());
        assertFalse(smelter.isMoving());
        assertTrue(smelter.isControlled());
    }

    /**
     * Test that in the automatic mode a Smelter stays where the player sent it until its next order, or until the mode is
     * chosen again.
     */
    @Test
    void testAutomaticHeld()
    {
        final World match = createMine(12, 14);
        final Colony player = match.getColony(Side.PLAYER);
        final Unit smelter = match.getUnit(0);
        match.getProspector(Side.PLAYER).setAutomatic(true);
        advance(match, 0.5);

        assertTrue(player.order(0, 8.5, 15.5));
        advance(match, 5.0);

        assertEquals(Target.NONE, smelter.getTarget());
        assertEquals(8.5, smelter.getX(), PRECISION);
        assertEquals(15.5, smelter.getY(), PRECISION);

        assertTrue(player.work(0, 1));
        advance(match, 6.0);

        assertEquals(2, smelter.getTarget());

        assertTrue(player.order(0, 8.5, 15.5));
        match.getProspector(Side.PLAYER).setAutomatic(true);
        advance(match, 1.0);

        assertEquals(Target.NONE, smelter.getTarget());

        match.getProspector(Side.PLAYER).setAutomatic(false);
        match.getProspector(Side.PLAYER).setAutomatic(true);
        advance(match, STEP);

        assertEquals(2, smelter.getTarget());
    }

    /**
     * Test that a press of copper in the automatic mode sends first the Smelter that waits, then one that found its work
     * by itself, and never one that was ordered to work. The manual mode leaves each at its work.
     */
    @Test
    void testAutomaticExtract()
    {
        final World match = createMine(12, 14, 13, 14, 14, 14);
        final Colony player = match.getColony(Side.PLAYER);
        match.getProspector(Side.PLAYER).setAutomatic(true);
        advance(match, STEP);

        assertTrue(player.order(2, 8.5, 15.5));
        assertEquals(1, match.getUnit(0).getTarget());
        assertEquals(1, match.getUnit(1).getTarget());
        assertEquals(2, player.extract(World.NONE, 2));
        final int second = player.extract(World.NONE, 2);
        assertNotEquals(World.NONE, second);
        assertNotEquals(2, second);
        assertEquals(1 - second, player.extract(World.NONE, 2));
        assertEquals(World.NONE, player.extract(World.NONE, 2));

        final World other = createMine(12, 14);
        final Colony manual = other.getColony(Side.PLAYER);
        other.getProspector(Side.PLAYER).setAutomatic(true);
        advance(other, STEP);
        other.getProspector(Side.PLAYER).setAutomatic(false);
        advance(other, STEP);

        assertEquals(1, other.getUnit(0).getTarget());
        assertEquals(World.NONE, manual.extract(World.NONE, 2));

        advance(other, 5.0);

        assertEquals(0, other.getDeposit(1));
        assertEquals(Target.NONE, other.getUnit(0).getTarget());
        assertEquals(0, manual.extract(World.NONE, 2));
    }

    /**
     * Test that a Microprocessor makes the units one after the other, paid when ordered, which come out beside it in
     * the field, and that it waits without power.
     */
    @Test
    void testMake()
    {
        assertTrue(colony.make(MAKER, UnitKind.SMELTER));
        assertTrue(colony.make(MAKER, UnitKind.SOLDERER));
        final int left = Colony.START_COPPER - UnitKind.SMELTER.getCost() - UnitKind.SOLDERER.getCost();
        assertEquals(left, colony.getCopper());
        assertFalse(colony.make(MAKER, UnitKind.SOLDERER));
        assertFalse(colony.make(CHIP, UnitKind.SOLDERER));
        final Workshop workshop = colony.getWorkshop(MAKER);
        assertEquals(2, workshop.getCount());
        assertEquals(UnitKind.SMELTER, workshop.getCurrent());

        colony.getGrid().remove(TRANSFORMER);
        play(2.0);

        assertEquals(0.0, workshop.getProgress(), PRECISION);
        assertFalse(colony.make(MAKER, UnitKind.SOLDERER));

        colony.getGrid().place(TRANSFORMER, ComponentKind.TRANSFORMER);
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
        assertTrue(colony.getGrid().getFootprint(MAKER).contains(world.getUnit(3).getX(), world.getUnit(3).getY(), 1.0));
        assertEquals(PowerGrid.NONE, colony.getGrid().find(world.getUnit(3).getX(), world.getUnit(3).getY(), 0.0));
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

        assertEquals(ComponentKind.TRANSFORMER.getSupply(), colony.getSupply());
        assertEquals(rest, colony.getLoad());

        assertTrue(colony.order(SOLDERER, 30.0, 6.0));
        world.update(STEP);

        assertEquals(rest - UnitKind.SOLDERER.getRestDraw() + UnitKind.SOLDERER.getDraw(), colony.getLoad());

        play(6.0);

        assertEquals(rest - UnitKind.SOLDERER.getRestDraw(), colony.getLoad());

        colony.getGrid().place(SMALL, ComponentKind.RELAY);
        assertTrue(colony.make(MAKER, UnitKind.SOLDERER));
        world.update(STEP);

        assertEquals(rest
                     - UnitKind.SOLDERER.getRestDraw()
                     + ComponentKind.RELAY.getDraw()
                     + ComponentKind.MICROPROCESSOR.getDraw(),
                     colony.getLoad());

        colony.getGrid().remove(TRANSFORMER);
        world.update(STEP);

        assertEquals(0, colony.getSupply());
        assertEquals(0, colony.getLoad());
    }

    /**
     * Test that a Solderer works out of the field on its charge, and leaves its work when it goes dormant.
     */
    @Test
    void testBuildOutOfField()
    {
        colony.getGrid().remove(TRANSFORMER);
        play(18.0);
        colony.getGrid().place(TRANSFORMER, ComponentKind.TRANSFORMER);
        assertTrue(colony.build(SOLDERER, SMALL, ComponentKind.RELAY));
        colony.getGrid().remove(TRANSFORMER);
        play(4.0);

        assertTrue(world.getUnit(SOLDERER).isDormant());
        assertEquals(Unit.NONE, world.getUnit(SOLDERER).getTarget());
        assertNotNull(world.getSite(SMALL));

        colony.getGrid().place(TRANSFORMER, ComponentKind.TRANSFORMER);
        assertTrue(colony.work(SOLDERER, SMALL));
        play(4.0);

        assertTrue(colony.getGrid().isPowered(SMALL));
    }

    /**
     * Test why a choice cannot be ordered: the copper first, no free Solderer, a Microprocessor that has all it takes to
     * make, and an overclock with nothing to make or too near the last one.
     */
    @Test
    void testRefusals()
    {
        assertNull(Refusal.find(colony, World.NONE, SMALL, ComponentKind.RELAY));
        assertEquals(Refusal.COPPER, Refusal.find(colony, World.NONE, SMALL, ComponentKind.TRANSFORMER));
        assertEquals(Refusal.IDLE, Refusal.find(colony, World.NONE, MAKER, Boost.OVERCLOCK));

        colony.earn(10_000);
        for (int i = 0; i < Workshop.CAPACITY; i++)
        {
            assertNull(Refusal.find(colony, World.NONE, MAKER, UnitKind.STATIC));
            assertTrue(colony.make(MAKER, UnitKind.STATIC));
        }
        assertEquals(Refusal.FULL, Refusal.find(colony, World.NONE, MAKER, UnitKind.STATIC));
        assertNull(Refusal.find(colony, World.NONE, MAKER, Boost.OVERCLOCK));
        assertTrue(colony.overclock(MAKER));
        assertEquals(Refusal.COOLING, Refusal.find(colony, World.NONE, MAKER, Boost.OVERCLOCK));

        assertTrue(colony.build(SOLDERER, SMALL, ComponentKind.RELAY));
        assertTrue(colony.build(OTHER, MEDIUM, ComponentKind.SPARK_GAP));
        assertEquals(Refusal.SOLDERER, Refusal.find(colony, SMELTER, SMALL, ComponentKind.RELAY));
        assertNull(Refusal.find(colony, SOLDERER, SMALL, ComponentKind.RELAY));
    }
}
