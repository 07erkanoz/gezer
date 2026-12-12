package com.erkanoz.gezer

internal class GeriCikis {
    private var ilkSekme: Long? = null
    private var ilkZaman = 0L

    fun basildi(sekmeId: Long, simdi: Long): Boolean {
        if (ilkSekme == sekmeId && simdi - ilkZaman in 0L..2_000L) {
            sifirla()
            return true
        }
        ilkSekme = sekmeId
        ilkZaman = simdi
        return false
    }

    fun sifirla() {
        ilkSekme = null
    }
}
