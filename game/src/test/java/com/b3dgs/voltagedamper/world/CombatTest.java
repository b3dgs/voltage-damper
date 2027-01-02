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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.voltagedamper.Game;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.FootprintSize;
import com.b3dgs.voltagedamper.board.Placement;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.board.Source;
import com.b3dgs.voltagedamper.board.Trace;
import com.b3dgs.voltagedamper.board.UnitStart;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;

/**
 * Test the fights of {@link World}, {@link Combat}, {@link Fight}, {@link Effects} and {@link Target}, what they destroy
 * and what they leave. Each player has a Transformer at an end of the board, whose field stops before the middle.
 */
final class CombatTest
{
    /** Precision of a place, in cells, and of a life. */
    private static final double PRECISION = 1.0E-6;
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / Game.RATE;
    /** The Transformer of the player, whose field ends at 19 cells. */
    private static final int HOME = 0;
    /** The Transformer of the opponent, whose field starts at 41 cells. */
    private static final int ENEMY = 1;
    /** An empty medium footprint joined to the Transformer of the player. */
    private static final int MEDIUM = 2;
    /** A relay of the opponent, joined to its Transformer. */
    private static final int RELAY = 3;

    /**
     * Create the test.
     */
    CombatTest()
    {
        super();
    }

    /**
     * Create a match.
     * 
     * @param units The units.
     * @return The match.
     */
    private static World createWorld(UnitStart... units)
    {
        final Footprint home = new Footprint("T1", 2, 8, FootprintSize.LARGE, false);
        final Footprint enemy = new Footprint("T2", 55, 8, FootprintSize.LARGE, false);
        final Footprint medium = new Footprint("C", 13, 8, FootprintSize.MEDIUM, false);
        final Footprint relay = new Footprint("D", 40, 9, FootprintSize.SMALL, false);
        return new World(new Board("test",
                                   60,
                                   20,
                                   List.of(home, enemy, medium, relay),
                                   List.of(new Trace(0.3, new double[] {1.0, 10.0, 2.5, 10.0}),
                                           new Trace(0.3, new double[] {59.0, 10.0, 57.5, 10.0}),
                                           new Trace(0.3, new double[] {5.5, 9.5, 13.5, 9.0}),
                                           new Trace(0.3, new double[] {55.5, 9.5, 41.5, 9.5})),
                                   List.of(new Placement(home, "transformer", Side.PLAYER, 0),
                                           new Placement(enemy, "transformer", Side.OPPONENT, 0),
                                           new Placement(relay, "diode", Side.OPPONENT, 0)),
                                   List.of(new Source("S1", 1.0, 10.0), new Source("S2", 59.0, 10.0)),
                                   List.of(units)));
    }

    /**
     * Play a match.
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
     * Count the arcs or the bursts that show.
     * 
     * @param world The match.
     * @param burst <code>true</code> for the bursts.
     * @return The count.
     */
    private static int count(World world, boolean burst)
    {
        final Effects effects = world.getEffects();
        int count = 0;
        for (int i = 0; i < Effects.CAPACITY; i++)
        {
            if (effects.getLeft(i) > 0.0 && effects.isBurst(i) == burst)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Test that a unit that fights arcs by itself at an enemy in its range, which loses its life, is lost at the end and
     * stays in the count of the units without being found any more.
     */
    @Test
    void testUnitLost()
    {
        final World world = createWorld(new UnitStart("static", Side.PLAYER, 10, 5),
                                        new UnitStart("solderer", Side.OPPONENT, 11, 5));
        final Unit enemy = world.getUnit(1);
        play(world, STEP);

        assertEquals(1, count(world, false));
        assertTrue(enemy.getLife() < 1.0);
        assertEquals(1.0, world.getUnit(0).getLife(), PRECISION);
        assertTrue(world.isStanding(Target.ofUnit(1), Side.OPPONENT));
        assertFalse(world.isStanding(Target.ofUnit(1), Side.PLAYER));
        assertEquals(Side.PLAYER, world.getEffects().getSide(0));

        while (!enemy.isLost())
        {
            world.update(STEP);
        }

        assertEquals(1, count(world, true));
        assertEquals(2, world.getUnitCount());
        assertEquals(World.NONE, world.findUnit(Side.OPPONENT, 11.5, 5.5, 2.0));
        assertFalse(world.isStanding(Target.ofUnit(1), Side.OPPONENT));

        play(world, 1.0);

        assertEquals(0, count(world, true));
        assertEquals(0, count(world, false));
        assertFalse(world.getUnit(0).isWorking());
    }

    /**
     * Test that the damage stays between its bounds, and that two units that arc at once hurt each other at once.
     */
    @Test
    void testDamage()
    {
        final World world = createWorld(new UnitStart("arc-caster", Side.PLAYER, 20, 5),
                                        new UnitStart("arc-caster", Side.OPPONENT, 24, 5));
        play(world, STEP);

        final double least = UnitKind.ARC_CASTER.getWeapon().least();
        final double most = UnitKind.ARC_CASTER.getWeapon().most();
        for (int i = 0; i < 2; i++)
        {
            final double lost = (1.0 - world.getUnit(i).getLife()) * UnitKind.ARC_CASTER.getLife();
            assertTrue(lost >= least - PRECISION && lost <= most + PRECISION, Double.toString(lost));
        }
        assertEquals(2, count(world, false));
    }

    /**
     * Test that a unit left alone goes for an enemy around it, not for a farther one, then comes back to its place.
     */
    @Test
    void testGuard()
    {
        final World world = createWorld(new UnitStart("static", Side.PLAYER, 10, 5),
                                        new UnitStart("solderer", Side.OPPONENT, 16, 5),
                                        new UnitStart("solderer", Side.OPPONENT, 24, 5));
        final Unit unit = world.getUnit(0);
        play(world, 1.5);

        assertTrue(unit.getX() > 13.0);
        assertTrue(world.getUnit(1).getLife() < 1.0);

        while (!world.getUnit(1).isLost())
        {
            world.update(STEP);
        }
        play(world, 3.0);

        assertEquals(10.5, unit.getX(), 1.0 + PRECISION);
        assertEquals(1.0, world.getUnit(2).getLife(), PRECISION);
        assertFalse(unit.isMoving());
    }

    /**
     * Test that a unit ordered to attack follows its enemy until it is in range, and that an order to move ends it.
     */
    @Test
    void testAttack()
    {
        final World world = createWorld(new UnitStart("arc-caster", Side.PLAYER, 10, 5),
                                        new UnitStart("solderer", Side.OPPONENT, 30, 5));
        final Colony player = world.getColony(Side.PLAYER);
        final Unit unit = world.getUnit(0);

        assertFalse(player.attack(0, HOME));
        assertFalse(player.attack(0, MEDIUM));
        assertTrue(player.attack(0, Target.ofUnit(1)));
        assertTrue(unit.getFight().isOrdered());

        play(world, 0.5);

        assertTrue(unit.isMoving());
        assertTrue(player.order(0, 10.5, 5.5));
        assertFalse(unit.getFight().isOrdered());
        assertEquals(Target.NONE, unit.getFight().getTarget());
        assertTrue(player.attack(0, Target.ofUnit(1)));

        play(world, 5.0);

        assertTrue(unit.getX() > 24.0 && unit.getX() < 27.0, Double.toString(unit.getX()));
        assertTrue(world.getUnit(1).getLife() < 1.0);
        assertFalse(unit.isControlled());
        assertFalse(player.attack(0, ENEMY));
        assertThrows(IllegalArgumentException.class, () -> player.attack(1, ENEMY));
    }

    /**
     * Test that only the units that fight attack, and that a dormant unit neither fights nor is fought.
     */
    @Test
    void testDormant()
    {
        final World world = createWorld(new UnitStart("solderer", Side.PLAYER, 10, 5),
                                        new UnitStart("static", Side.OPPONENT, 25, 5),
                                        new UnitStart("static", Side.PLAYER, 15, 5));

        assertFalse(world.getColony(Side.PLAYER).attack(0, ENEMY));

        play(world, Unit.FULL_CHARGE + 1.0);

        assertTrue(world.getUnit(1).isDormant());

        assertTrue(world.getColony(Side.PLAYER).order(2, 24.5, 5.5));
        play(world, 4.0);

        assertEquals(24.5, world.getUnit(2).getX(), PRECISION);
        assertEquals(1.0, world.getUnit(2).getLife(), PRECISION);
        assertEquals(1.0, world.getUnit(1).getLife(), PRECISION);
    }

    /**
     * Test that a component whose life ends leaves its footprint empty, and its field goes with it.
     */
    @Test
    void testComponentLost()
    {
        final World world = createWorld(new UnitStart("static", Side.PLAYER, 42, 9));
        final Colony opponent = world.getColony(Side.OPPONENT);

        assertTrue(opponent.getGrid().isInField(37.0, 9.5));
        play(world, 0.5);

        final double life = opponent.getBreaker().getLife(RELAY);
        assertTrue(life < 1.0);

        opponent.getBreaker().hurt(RELAY, ComponentKind.RELAY.getLife());
        play(world, STEP);

        assertTrue(opponent.getGrid().isEmpty(RELAY));
        assertFalse(opponent.getGrid().isInField(37.0, 9.5));
        assertNull(world.getLayout().getSide(RELAY));
        assertEquals(1, count(world, true));
        assertNull(world.getWinner());
    }

    /**
     * Test that the one who loses its Transformer loses the match, which stops there.
     */
    @Test
    void testVictory()
    {
        final World world = createWorld(new UnitStart("solderer", Side.PLAYER, 10, 5));
        world.getColony(Side.OPPONENT).getBreaker().hurt(ENEMY, ComponentKind.TRANSFORMER.getLife());

        assertNull(world.getWinner());

        play(world, STEP);

        assertEquals(Side.PLAYER, world.getWinner());
        assertTrue(world.getColony(Side.PLAYER).order(0, 15.5, 5.5));
        play(world, 1.0);
        assertEquals(10.5, world.getUnit(0).getX(), PRECISION);

        final World lost = createWorld();
        lost.getColony(Side.PLAYER).getBreaker().hurt(HOME, ComponentKind.TRANSFORMER.getLife());
        play(lost, STEP);

        assertEquals(Side.OPPONENT, lost.getWinner());
    }

    /**
     * Test that a spark gap arcs at an enemy in its range while it has power, draws its current only then, and that an
     * enemy out of its range is safe.
     */
    @Test
    void testSparkGap()
    {
        final World world = createWorld(new UnitStart("smelter", Side.OPPONENT, 14, 4),
                                        new UnitStart("smelter", Side.OPPONENT, 22, 9));
        final Colony player = world.getColony(Side.PLAYER);
        play(world, STEP);

        assertEquals(0, player.getLoad());

        player.place(MEDIUM, ComponentKind.SPARK_GAP);
        play(world, STEP);

        assertEquals(1, count(world, false));
        assertEquals(ComponentKind.SPARK_GAP.getDraw(), player.getLoad());
        assertTrue(world.getUnit(0).getLife() < 1.0);

        final double life = world.getUnit(0).getLife();
        player.getGrid().trip(player.getGrid().getSection(MEDIUM));
        play(world, 2.0);

        assertEquals(life, world.getUnit(0).getLife(), PRECISION);
        assertTrue(player.reset());
        play(world, 12.0);

        assertTrue(world.getUnit(0).isLost());
        assertEquals(1.0, world.getUnit(1).getLife(), PRECISION);
        assertEquals(0, player.getLoad());
    }

    /**
     * Test that a Smelter melts a dormant enemy for half of its copper, and nothing else of the enemy.
     */
    @Test
    void testSalvage()
    {
        final World world = createWorld(new UnitStart("smelter", Side.PLAYER, 10, 5),
                                        new UnitStart("static", Side.OPPONENT, 18, 5));
        final Colony player = world.getColony(Side.PLAYER);

        assertFalse(player.hasWork(0, Target.ofUnit(1)));

        play(world, Unit.FULL_CHARGE + 0.1);

        assertTrue(world.getUnit(1).isDormant());
        assertTrue(player.hasWork(0, Target.ofUnit(1)));
        assertFalse(player.hasWork(0, Target.ofUnit(0)));
        assertFalse(player.hasWork(0, ENEMY));
        assertTrue(player.work(0, Target.ofUnit(1)));

        play(world, 3.0);

        assertTrue(world.getUnit(0).isWorking());
        assertFalse(world.getUnit(1).isLost());

        play(world, Labor.MELT_TIME);

        assertTrue(world.getUnit(1).isLost());
        assertEquals(Colony.START_COPPER + UnitKind.STATIC.getCost() / Labor.SALVAGE, player.getCopper());
        assertEquals(Target.NONE, world.getUnit(0).getTarget());
    }

    /**
     * Test that what is being soldered can be undone, its copper lost.
     */
    @Test
    void testSiteUndone()
    {
        final World world = createWorld(new UnitStart("solderer", Side.PLAYER, 14, 11),
                                        new UnitStart("arc-caster", Side.OPPONENT, 17, 4));
        final Colony player = world.getColony(Side.PLAYER);
        player.earn(ComponentKind.SPARK_GAP.getCost());

        assertTrue(player.build(0, MEDIUM, ComponentKind.SPARK_GAP));
        assertNotNull(world.getSite(MEDIUM));
        final int copper = player.getCopper();
        world.getUnit(0).hurt(UnitKind.SOLDERER.getLife());
        for (int i = 0; i < 15 * Game.RATE && world.getSite(MEDIUM) != null; i++)
        {
            world.update(STEP);
        }

        assertNull(world.getSite(MEDIUM));
        assertTrue(world.getLayout().isEmpty(MEDIUM));
        assertTrue(player.getCopper() >= copper);
    }

    /**
     * Test that the same seed gives the same fight, and another one another fight.
     */
    @Test
    void testSeed()
    {
        final double[] lives = new double[3];
        for (int i = 0; i < lives.length; i++)
        {
            final Board board = new Board("test",
                                          60,
                                          20,
                                          List.of(),
                                          List.of(),
                                          List.of(),
                                          List.of(),
                                          List.of(new UnitStart("arc-caster", Side.PLAYER, 20, 5),
                                                  new UnitStart("arc-caster", Side.OPPONENT, 24, 5)));
            final World world = new World(board, World.SEED + i / 2);
            play(world, 6.0);

            assertNull(world.getWinner());
            lives[i] = world.getUnit(0).getLife() + 2.0 * world.getUnit(1).getLife();
        }

        assertEquals(lives[0], lives[1], 0.0);
        assertNotEquals(lives[0], lives[2], 0.0);
    }
}
