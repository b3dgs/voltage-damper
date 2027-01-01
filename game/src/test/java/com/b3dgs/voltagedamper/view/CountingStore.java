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

import com.b3dgs.lionengine.render.TextureStore;

/**
 * A store of textures that counts those alive, and can refuse one.
 */
final class CountingStore implements TextureStore
{
    /** The textures created. */
    private int created;
    /** The textures released. */
    private int released;
    /** The rank of the creation that fails, from 1, or 0 for none. */
    private int failing;

    /**
     * Create the store.
     */
    CountingStore()
    {
        super();
    }

    /**
     * Make a later creation fail.
     * 
     * @param rank The rank of the creation that fails, from 1.
     */
    void failAt(int rank)
    {
        failing = rank;
    }

    /**
     * Get the number of textures created.
     * 
     * @return The count.
     */
    int getCreated()
    {
        return created;
    }

    /**
     * Get the number of textures alive.
     * 
     * @return The count.
     */
    int getAlive()
    {
        return created - released;
    }

    @Override
    public int create(int width, int height, int[] argb)
    {
        if (created + 1 == failing)
        {
            throw new IllegalStateException("Refused texture " + failing);
        }
        created++;
        return created;
    }

    @Override
    public void prepare(int texture)
    {
        // Nothing to prepare.
    }

    @Override
    public void release(int texture)
    {
        released++;
    }
}
