package com.example.data

import java.util.Locale

object CategoryCatalog {
    const val FRUTTA_E_VERDURA = "Frutta e Verdura"
    const val LATTICINI = "Latticini"
    const val CARNE_E_PESCE = "Carne e Pesce"
    const val PANE_E_FORNO = "Pane e Forno"
    const val DISPENSA = "Dispensa"
    const val BEVANDE = "Bevande"
    const val SURGELATI = "Surgelati"
    const val PULIZIA_CASA = "Pulizia Casa"
    const val CURA_PERSONALE = "Cura Personale"
    const val ALTRO = "Altro"

    val ALL: List<String> = listOf(
        FRUTTA_E_VERDURA,
        LATTICINI,
        CARNE_E_PESCE,
        PANE_E_FORNO,
        DISPENSA,
        BEVANDE,
        SURGELATI,
        PULIZIA_CASA,
        CURA_PERSONALE,
        ALTRO
    )

    fun promptList(): String = ALL.joinToString(", ")

    fun normalize(raw: String?): String {
        val cat = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (cat.isBlank()) return ALTRO
        return when {
            cat.contains("frutt") || cat.contains("verdur") || cat.contains("ortofrutta") || cat.contains("insalat") -> FRUTTA_E_VERDURA
            cat.contains("latte") || cat.contains("lattic") || cat.contains("formagg") || cat.contains("uov") || cat.contains("burro") || cat.contains("yogurt") -> LATTICINI
            cat.contains("carne") || cat.contains("pesce") || cat.contains("pollo") || cat.contains("macell") || cat.contains("pescher") || cat.contains("affettat") -> CARNE_E_PESCE
            cat.contains("pane") || cat.contains("forno") || cat.contains("biscott") || cat.contains("merend") || cat.contains("pasticc") || cat.contains("dolc") || cat.contains("carboidrat") -> PANE_E_FORNO
            cat.contains("bevand") || cat.contains("acqua") || cat.contains("vino") || cat.contains("birra") || cat.contains("succo") || cat.contains("caffè") || cat.contains("caffe") -> BEVANDE
            cat.contains("surgel") || cat.contains("gelat") || cat.contains("sottozero") -> SURGELATI
            cat.contains("dispens") || cat.contains("pasta") || cat.contains("riso") || cat.contains("scatol") || cat.contains("sugo") || cat.contains("farina") || cat.contains("olio") || cat.contains("sale") || cat.contains("zucchero") || cat.contains("condiment") -> DISPENSA
            cat.contains("puliz") || cat.contains("igien") || cat.contains("detersiv") || cat.contains("casa") -> PULIZIA_CASA
            cat.contains("person") || cat.contains("cura") || cat.contains("shampoo") || cat.contains("dentifric") || cat.contains("sapone") -> CURA_PERSONALE
            else -> ALL.find { it.equals(raw?.trim(), ignoreCase = true) } ?: ALTRO
        }
    }

    fun smartNormalize(productName: String, rawCategory: String?): String {
        val direct = normalize(rawCategory)
        if (direct != ALTRO) return direct
        val n = productName.trim().lowercase(Locale.ROOT)
        if (n.isBlank()) return ALTRO
        return when {
            listOf("mel", "banan", "pomodor", "insalat", "patat", "cipoll", "carot", "zucchin", "aranc", "limon", "pera", "pere", "uva", "fragol", "verdura", "frutta", "spinac", "avocado").any { it in n } -> FRUTTA_E_VERDURA
            listOf("latte", "yogurt", "mozzarell", "parmigian", "grana", "formagg", "burro", "ricott", "panna", "uov", "stracchino", "gorgonzola", "provol").any { it in n } -> LATTICINI
            listOf("poll", "petto", "tacchin", "manzo", "maiale", "vitello", "bistecc", "macinato", "salsicc", "prosciutto", "bresaola", "salame", "salmone", "tonno", "merluzz", "pesce", "gamber").any { it in n } -> CARNE_E_PESCE
            listOf("pane", "baguette", "focacci", "pancarr", "fette biscott", "biscott", "brioche", "cornett", "crackers", "grissin", "pizza", "torta").any { it in n } -> PANE_E_FORNO
            listOf("acqua", "vino", "birra", "succo", "spremuta", "coca", "aranciata", "tè", "the", "caffè", "caffe", "tisana", "bibita").any { it in n } -> BEVANDE
            listOf("surgelat", "gelato", "piselli surgel", "bastoncini", "sofficini").any { it in n } -> SURGELATI
            listOf("pasta", "spaghetti", "penne", "fusilli", "riso", "risotto", "olio", "aceto", "sale", "zucchero", "farina", "passata", "pelati", "sugo", "pesto", "tonno in scatola", "ceci", "fagioli", "miele", "marmellat", "nutella", "cereali").any { it in n } -> DISPENSA
            listOf("detersivo", "sapone piatti", "candeggina", "carta igienica", "scottex", "tovagliol", "spugna", "sacchetti", "ammorbidente", "sgrassatore").any { it in n } -> PULIZIA_CASA
            listOf("shampoo", "bagnoschiuma", "dentifricio", "spazzolino", "deodorante", "crema", "rasoio", "fazzoletti").any { it in n } -> CURA_PERSONALE
            else -> ALTRO
        }
    }
}
