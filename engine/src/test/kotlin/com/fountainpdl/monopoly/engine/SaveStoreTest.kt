package com.fountainpdl.monopoly.engine

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class SaveStoreTest {
    @Test fun savesListsLoadsPrunesAndIgnoresCorruptFiles() {
        val dir = Files.createTempDirectory("rts-saves").toFile()
        try {
            val store = SaveStore(dir, maxSaves = 2)
            val s1 = GameState.create(Setup.vsAi("Me", 2, PlayerKind.AI_NORMAL), GameConfig(seed = 1))
            val s2 = Engine.apply(s1, Action.RollDice)

            store.save("a", s1, "A", "first", now = 1)
            store.save("b", s2, "B", "second", now = 2)
            assertEquals(listOf("b", "a"), store.list().map { it.id })
            assertEquals(s1, store.load("a"))
            assertEquals(s2, store.load("b"))

            store.save("c", s1, "C", "third", now = 3)
            assertEquals(listOf("c", "b"), store.list().map { it.id })
            assertEquals(null, store.load("a"))

            File(dir, "broken.json").writeText("not json at all")
            assertEquals(listOf("c", "b"), store.list().map { it.id })

            store.delete("b")
            assertEquals(listOf("c"), store.list().map { it.id })
            store.deleteAll()
            assertEquals(emptyList(), store.list())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun aGameInTheMiddleOfAnAuctionSurvivesASaveAndLoad() {
        val dir = Files.createTempDirectory("rts-saves").toFile()
        try {
            val store = SaveStore(dir)
            var s = GameState.create(Setup.vsAi("Me", 2, PlayerKind.AI_NORMAL), GameConfig(seed = 4))
            for (seed in 0L..300L) {
                val t = Engine.apply(GameState.create(Setup.vsAi("Me", 2, PlayerKind.AI_NORMAL), GameConfig(seed = seed)), Action.RollDice)
                if (t.phase == Phase.AWAIT_BUY_DECISION) {
                    s = Engine.apply(t, Action.DeclineProperty)
                    break
                }
            }
            assertEquals(Phase.AUCTION, s.phase)
            store.save("x", s, "t", "s")
            assertEquals(s, store.load("x"))
        } finally {
            dir.deleteRecursively()
        }
    }
}
