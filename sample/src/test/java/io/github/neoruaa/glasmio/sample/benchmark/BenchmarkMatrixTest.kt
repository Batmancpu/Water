package io.github.neoruaa.glasmio.sample.benchmark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BenchmarkMatrixTest {
    @Test
    fun declaresAllThirtyFourGroupsWithStableUniqueIds() {
        assertTrue(BenchmarkMatrix.validate().joinToString("\n"), BenchmarkMatrix.validate().isEmpty())
        assertEquals(34, BenchmarkMatrix.groups.size)
        assertEquals(34, BenchmarkMatrix.groups.map { it.id }.distinct().size)
    }

    @Test
    fun expandsEveryTargetAcrossBothThemesAndProfiles() {
        val expected = BenchmarkMatrix.groups.sumOf { it.targets.size * 4 }
        assertEquals(expected, BenchmarkMatrix.expectedCells.size)
        assertEquals(expected, BenchmarkMatrix.expectedCells.distinct().size)
        BenchmarkMatrix.groups.forEach { group ->
            group.targets.forEach { target ->
                assertEquals(4, BenchmarkMatrix.expectedCells.count { it.groupId == group.id && it.targetId == target })
            }
        }
    }

    @Test
    fun eachGroupHasAnActionAndEvidenceContract() {
        assertTrue(BenchmarkMatrix.groups.all { it.actions.isNotEmpty() && it.expectedEvidence.isNotBlank() })
    }
}
