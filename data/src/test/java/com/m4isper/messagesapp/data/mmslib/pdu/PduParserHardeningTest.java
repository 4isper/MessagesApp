package com.m4isper.messagesapp.data.mmslib.pdu;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.util.SparseArray;

import java.io.ByteArrayInputStream;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/**
 * Границы разбора недоверенных MMS PDU: длины из uintvar не должны приводить
 * к огромным аллокациям, бесконечным циклам или выходу за пределы массива.
 */
@RunWith(RobolectricTestRunner.class)
public class PduParserHardeningTest {
    @Test(timeout = 2_000)
    public void skipWapValueRejectsOversizedLengthWithoutAllocating() {
        ByteArrayInputStream stream = new ByteArrayInputStream(new byte[] {1, 2, 3, 4});

        assertEquals(-1, PduParser.skipWapValue(stream, Integer.MAX_VALUE));
        assertEquals(4, stream.available());
    }

    @Test(timeout = 2_000)
    public void skipWapValueSkipsOnlyWithinTheStream() {
        ByteArrayInputStream stream = new ByteArrayInputStream(new byte[] {1, 2, 3, 4});

        assertEquals(2, PduParser.skipWapValue(stream, 2));
        assertEquals(2, stream.available());
        assertEquals(-1, PduParser.skipWapValue(stream, 3));
        assertEquals(2, stream.available());
    }

    @Test(timeout = 2_000)
    public void contentTypeParamsStopOnAbsurdLength() {
        ByteArrayInputStream stream =
                new ByteArrayInputStream(new byte[] {(byte) PduPart.P_TYPE, (byte) 0x84});

        PduParser.parseContentTypeParams(stream, new SparseArray<>(), Integer.MAX_VALUE);

        assertEquals(2, stream.available());
    }

    @Test(timeout = 2_000)
    public void parsePartsRejectsHugePartDataLength() {
        // count=1, headerLength=1, dataLength=0x7FFFFFFF, content-type=0x84
        byte[] pdu = {
            0x01, 0x01, (byte) 0x87, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, 0x7F, (byte) 0x84,
        };
        PduParser parser = new PduParser(pdu, true);

        assertNull(parser.parseParts(new ByteArrayInputStream(pdu)));
    }

    @Test(timeout = 2_000)
    public void contentTypeWithUnknownShortTypeFallsBackToWildcard() {
        ByteArrayInputStream stream = new ByteArrayInputStream(new byte[] {(byte) 0xFF});

        byte[] type = PduParser.parseContentType(stream, null);

        assertArrayEquals("*/*".getBytes(), type);
    }
}
