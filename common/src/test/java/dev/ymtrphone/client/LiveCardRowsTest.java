package dev.ymtrphone.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LiveCardRowsTest {
    @Test
    void aLongPlatformNameCannotConsumeTheFormationRow() {
        String formation = "2 节编组";
        LiveCardRows.Rows train = LiveCardRows.train("停靠中", "这是一个很长很长的站台名称", formation);
        assertEquals("2 节编组", train.formation());
        assertTrue(train.detail().contains("这是一个很长很长的站台名称"));

        LiveCardRows.Rows arrival = LiveCardRows.arrival("这是一个很长很长的站台名称", formation);
        assertEquals("2 节编组", arrival.formation());
        assertEquals("这是一个很长很长的站台名称", arrival.detail());
    }
}
