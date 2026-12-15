package org.connecthub.common;

import org.connecthub.common.exception.ServiceFailure;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class PageRequestTest {
    @Test void preservesLegacyModeWithoutParameters() { assertNull(PageRequest.parse(null, null)); }
    @Test void defaultsAndOffsets() {
        assertEquals(new PageRequest(0, 10), PageRequest.parse(null, "10"));
        assertEquals(new PageRequest(1, 20), PageRequest.parse("1", null));
        assertEquals(300, PageRequest.parse("3", "100").offset());
        var page = new PageRequest(2, 10).result(List.of("U1"), 21);
        assertEquals(21, page.total());
        assertEquals(2, page.page());
        assertEquals(List.of("U1"), page.items());
        assertThrows(UnsupportedOperationException.class, () -> page.items().add("U2"));
    }
    @ParameterizedTest
    @CsvSource({"-1,20", "0,0", "1,101", "x,20", "1,x", "2147483647,100", "2147483648,1", "'',20", "1,''"})
    void rejectsInvalidParameters(String page, String size) {
        var error = assertThrows(ServiceFailure.class, () -> PageRequest.parse(page, size));
        assertEquals(ServiceFailure.Reason.INVALID_INPUT, error.reason());
    }
}
