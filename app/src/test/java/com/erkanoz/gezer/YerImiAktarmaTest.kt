package com.erkanoz.gezer

import com.erkanoz.gezer.yerimi.NetscapeYerImleri
import org.junit.Assert.assertEquals
import org.junit.Test

class YerImiAktarmaTest {
    /** Chrome'un "Yer işaretlerini dışa aktar" çıktısının kısaltılmış hali. */
    private val chrome = """
        <!DOCTYPE NETSCAPE-Bookmark-file-1>
        <META HTTP-EQUIV="Content-Type" CONTENT="text/html; charset=UTF-8">
        <TITLE>Bookmarks</TITLE>
        <H1>Bookmarks</H1>
        <DL><p>
            <DT><H3 ADD_DATE="1" PERSONAL_TOOLBAR_FOLDER="true">Yer işaretleri çubuğu</H3>
            <DL><p>
                <DT><A HREF="https://avukatos.com.tr/" ADD_DATE="1">AvukatOS</A>
                <DT><H3>Hukuk</H3>
                <DL><p>
                    <DT><A HREF="https://www.mevzuat.gov.tr/">Mevzuat &amp; Kanunlar</A>
                </DL><p>
                <DT><A HREF="javascript:alert(1)">Kötü</A>
            </DL><p>
            <DT><A HREF="https://ornek.com/a?b=1&amp;c=2">Diğer</A>
        </DL><p>
    """.trimIndent()

    @Test fun klasorlerVeVarliklar() {
        val l = NetscapeYerImleri.coz(chrome)
        assertEquals(3, l.size)
        assertEquals("Yer işaretleri çubuğu", l[0].klasor)
        assertEquals("Mevzuat & Kanunlar", l[1].baslik)
        assertEquals("Yer işaretleri çubuğu / Hukuk", l[1].klasor)
        assertEquals("https://ornek.com/a?b=1&c=2", l[2].adres)
        assertEquals("", l[2].klasor)
    }
}
