package com.arthou.ducard.data;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SpeechClockTest {
    @Test void holdSpeedsUpAndReleaseReturnsToNormalWithoutJumping() {
        var clock=new SpeechClock();clock.start(20);
        clock.advance(2,false,false,true);assertEquals(2,clock.seconds());
        clock.advance(3,true,false,true);assertEquals(8,clock.seconds());assertEquals(2,clock.speed());
        clock.advance(2,false,false,true);assertEquals(10,clock.seconds());assertEquals(1,clock.speed());
    }
    @Test void TypingSpacesAndLosingFocusNeverAccelerateDialogue() {
        var clock=new SpeechClock();clock.start(20);
        clock.advance(2,true,true,true);assertEquals(2,clock.seconds());assertEquals(1,clock.speed());
        clock.advance(2,true,false,false);assertEquals(4,clock.seconds());assertEquals(1,clock.speed());
    }
    @Test void skipAndReplayResetTheWholeSharedTimeline() {
        var clock=new SpeechClock();clock.start(3);clock.advance(1,true,false,true);clock.skip();
        assertTrue(clock.finished());assertEquals(3,clock.seconds());assertEquals(1,clock.speed());
        clock.start(3);assertEquals(0,clock.seconds());assertFalse(clock.finished());assertEquals(1,clock.speed());
    }
    @Test void remainsBoundedAtTheEndAndIgnoresInvalidDeltas() {
        var clock=new SpeechClock();clock.start(3);
        clock.advance(Double.NaN,true,false,true);clock.advance(-1,true,false,true);assertEquals(0,clock.seconds());
        clock.advance(100,true,false,true);assertEquals(3,clock.seconds());assertEquals(1,clock.fraction());
    }
}
