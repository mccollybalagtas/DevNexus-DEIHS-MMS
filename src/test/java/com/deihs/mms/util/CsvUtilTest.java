package com.deihs.mms.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CsvUtilTest {
    @Test void neutralizesFormulaCells() {
        assertEquals("'=SUM(A1:A2)", CsvUtil.escape("=SUM(A1:A2)"));
        assertEquals("'+cmd", CsvUtil.escape("+cmd"));
        assertEquals("'-1", CsvUtil.escape("-1"));
        assertEquals("'@foo", CsvUtil.escape("@foo"));
    }
    @Test void quotesNormalCsvChars() {
        assertEquals("\"a,b\"", CsvUtil.escape("a,b"));
        assertEquals("\"a\"\"b\"", CsvUtil.escape("a\"b"));
    }
    @Test void leavesPlainValues() {
        assertEquals("hello", CsvUtil.escape("hello"));
        assertEquals("", CsvUtil.escape(null));
    }
}
