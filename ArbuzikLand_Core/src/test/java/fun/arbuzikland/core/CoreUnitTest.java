package fun.arbuzikland.core;

import fun.arbuzikland.api.economy.Currency;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CoreUnitTest {

    @Test
    void varIntRoundTrip() {
        String small = "{\"v\":1,\"t\":\"hi\",\"d\":{}}";
        assertEquals(small, ModBridge.decode(ModBridge.encode(small)));
        String big = "{\"x\":\"" + "арбуз".repeat(100) + "\"}"; // > 127 байт — двухбайтовая длина
        assertEquals(big, ModBridge.decode(ModBridge.encode(big)));
        assertArrayEquals(new byte[]{2, '{', '}'}, ModBridge.encode("{}"));
    }

    @Test
    void decodeRejectsGarbage() {
        assertNull(ModBridge.decode(new byte[0]));
        assertNull(ModBridge.decode(new byte[]{5, 'a'}));        // длина не сходится
        assertNull(ModBridge.decode(new byte[]{(byte) 0x80}));   // обрывок VarInt
        assertNull(ModBridge.decode(new byte[ModBridge.MAX_IN + 1]));
    }

    @Test
    void envelope() {
        assertEquals("{\"v\":1,\"t\":\"combat\",\"d\":{}}", ModBridge.envelope("combat", null));
    }

    @Test
    void currencyWords() {
        assertEquals("монета", Currency.COINS.word(1));
        assertEquals("монеты", Currency.COINS.word(3));
        assertEquals("монет", Currency.COINS.word(11));
        assertEquals("монета", Currency.COINS.word(21));
        assertEquals("ломтиков", Currency.SLICES.word(0));
        assertEquals("1 234 монеты", Currency.COINS.format(1234));
        assertEquals("149 ломтиков", Currency.SLICES.format(149));
    }
}
