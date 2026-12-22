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

package com.sk89q.worldguard.protection.regions;

import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.util.Location;
import com.sk89q.worldedit.world.NullWorld;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.ApplicableRegionSet;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.managers.index.HashMapIndex;
import com.sk89q.worldguard.protection.managers.storage.MemoryRegionDatabase;
import com.sk89q.worldguard.protection.regions.RegionQuery.QueryOption;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class QueryCacheTest {

    private static RegionManager createManager() {
        return new RegionManager(new MemoryRegionDatabase(), new HashMapIndex.Factory(),
                WorldGuard.getInstance().getFlagRegistry());
    }

    private static ProtectedRegion cuboid(String id, int min, int max) {
        return new ProtectedCuboidRegion(id, BlockVector3.at(min, 0, min), BlockVector3.at(max, 255, max));
    }

    private static Location at(int x, int y, int z) {
        return new Location(NullWorld.getInstance(), x, y, z);
    }

    @Test
    public void testResultsAreCachedUntilInvalidated() {
        RegionManager manager = createManager();
        manager.addRegion(cuboid("a", 0, 10));
        QueryCache cache = new QueryCache();

        ApplicableRegionSet first = cache.queryContains(manager, at(5, 64, 5), QueryOption.COMPUTE_PARENTS);
        assertEquals(1, first.size());

        // A region added afterwards is not seen while the entry is cached...
        manager.addRegion(cuboid("b", 0, 10));
        assertSame(first, cache.queryContains(manager, at(5, 64, 5), QueryOption.COMPUTE_PARENTS));

        // ...and is seen once the cache has been invalidated
        cache.invalidateAll();
        assertEquals(2, cache.queryContains(manager, at(5, 64, 5), QueryOption.COMPUTE_PARENTS).size());
    }

    @Test
    public void testInvalidateEmptyCacheAndReuse() {
        RegionManager manager = createManager();
        manager.addRegion(cuboid("a", 0, 10));
        QueryCache cache = new QueryCache();

        cache.invalidateAll();
        cache.invalidateAll();
        assertEquals(1, cache.queryContains(manager, at(1, 1, 1), QueryOption.SORT).size());
        cache.invalidateAll();
        assertEquals(1, cache.queryContains(manager, at(1, 1, 1), QueryOption.NONE).size());
        assertEquals(0, cache.queryContains(manager, at(50, 1, 50), QueryOption.NONE).size());
    }

    @Test
    public void testConcurrentQueriesAndInvalidations() throws Exception {
        RegionManager manager = createManager();
        manager.addRegion(cuboid("a", 0, 100));
        QueryCache cache = new QueryCache();

        int threads = 4;
        ExecutorService executor = Executors.newFixedThreadPool(threads + 1);
        AtomicBoolean stop = new AtomicBoolean();
        AtomicBoolean wrong = new AtomicBoolean();
        CountDownLatch started = new CountDownLatch(threads);
        List<Future<?>> futures = new ArrayList<>();
        for (int t = 0; t < threads; t++) {
            futures.add(executor.submit(() -> {
                started.countDown();
                int i = 0;
                while (!stop.get()) {
                    int x = (i++ * 7) % 200;
                    ApplicableRegionSet set = cache.queryContains(manager, at(x, 64, x), QueryOption.COMPUTE_PARENTS);
                    if ((x <= 100) != (set.size() == 1)) {
                        wrong.set(true);
                    }
                }
            }));
        }
        futures.add(executor.submit(() -> {
            while (!stop.get()) {
                cache.invalidateAll();
            }
        }));

        assertTrue(started.await(10, TimeUnit.SECONDS));
        Thread.sleep(1000);
        stop.set(true);
        for (Future<?> future : futures) {
            future.get(10, TimeUnit.SECONDS);
        }
        executor.shutdownNow();
        assertFalse(wrong.get(), "A query returned a region set that does not match the region layout");
    }
}
