package com.acropin.owner

import com.acropin.owner.data.remote.PhotoBoard
import com.acropin.owner.data.remote.PhotoJob
import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoBoardTest {
    @Test fun estimateIncludesSelectedAndUnfinishedJobs() {
        val jobs = listOf("Uploaded","Queued","Processing","Quality Check","Completed","Failed")
            .map { PhotoJob(it,"dish",it,if (it == "Completed") 100 else 0) }
        val board = PhotoBoard(true, emptyList(), jobs, emptyList(), 8, 100)
        assertEquals(4, board.pending)
        assertEquals(48, board.estimate(2))
        assertEquals(12, board.copy(seconds = 3).estimate(0))
    }
}
