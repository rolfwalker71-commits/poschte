package ch.rolfwalker.poschte.core

data class Entry(val name: String, val category: String, val image: String)

object Catalog {
    /** Pictures that exist in assets/artikel. Everything else gets a letter tile for now. */
    private val pictures = mapOf(
        "Rüebli" to "ruebli", "Milch" to "milch", "Brot" to "brot", "Eier" to "eier", "Äpfel" to "apfel",
        "Bananen" to "banane", "Tomaten" to "tomate", "Käse" to "kaese", "Butter" to "butter", "Teigwaren" to "teigwaren",
        "Kaffee" to "kaffee", "Gurke" to "gurke", "Härdöpfel" to "haerdoepfel", "Joghurt" to "joghurt",
        "WC-Papier" to "wcpapier", "Schoggi" to "schoggi", "Zopf" to "zopf",
    )

    private val raw = listOf(
        "Früchte und Gemüse" to "Rüebli,Äpfel,Bananen,Tomaten,Gurke,Härdöpfel,Zwiebeln,Knoblauch,Peperoni,Zucchetti,Aubergine,Kopfsalat,Nüsslisalat,Eisbergsalat,Rucola,Spinat,Broccoli,Blumenkohl,Kohlrabi,Lauch,Sellerie,Fenchel,Randen,Radieschen,Kürbis,Süsskartoffeln,Champignons,Spargeln,Bohnen,Kefen,Mais,Avocado,Zitronen,Limetten,Orangen,Mandarinen,Grapefruit,Birnen,Trauben,Erdbeeren,Himbeeren,Heidelbeeren,Kirschen,Aprikosen,Pfirsiche,Nektarinen,Zwetschgen,Melone,Wassermelone,Ananas,Mango,Kiwi,Ingwer,Petersilie,Schnittlauch,Basilikum,Rhabarber,Wirz,Rotkabis,Weisskabis,Rosenkohl,Chicorée,Schalotten",
        "Brot und Backwaren" to "Brot,Zopf,Ruchbrot,Vollkornbrot,Toastbrot,Baguette,Brötli,Weggli,Gipfeli,Laugenbrötli,Knäckebrot,Zwieback,Pizzateig,Kuchenteig,Blätterteig,Tortillas,Fladenbrot,Kuchen,Nussgipfel,Paniermehl",
        "Milchprodukte und Eier" to "Milch,Butter,Joghurt,Käse,Eier,Rahm,Sauerrahm,Crème fraîche,Quark,Hüttenkäse,Frischkäse,Mozzarella,Parmesan,Gruyère,Emmentaler,Appenzeller,Raclettekäse,Fonduemischung,Reibkäse,Feta,Mascarpone,Ricotta,Margarine,Buttermilch,Kaffeerahm,Pflanzendrink,Tofu",
        "Fleisch und Fisch" to "Poulet,Pouletbrust,Hackfleisch,Rindfleisch,Schweinefleisch,Kalbfleisch,Geschnetzeltes,Plätzli,Braten,Steak,Bratwurst,Cervelat,Wienerli,Salami,Schinken,Speck,Aufschnitt,Rohschinken,Bündnerfleisch,Fleischkäse,Lachs,Räucherlachs,Forelle,Crevetten,Fischstäbli,Thon",
        "Tiefkühlprodukte" to "Glace,Pizza,Pommes frites,Tiefkühlgemüse,Spinat tiefgekühlt,Tiefkühlfrüchte,Frühlingsrollen,Chicken Nuggets,Kroketten,Lasagne,Eiswürfel",
        "Vorrat" to "Teigwaren,Spaghetti,Penne,Hörnli,Reis,Risottoreis,Polenta,Couscous,Linsen,Kichererbsen,Mehl,Zucker,Puderzucker,Vanillezucker,Backpulver,Hefe,Haferflocken,Müesli,Cornflakes,Konfi,Honig,Nutella,Erdnussbutter,Pelati,Tomatenpüree,Tomatensauce,Pesto,Bouillon,Suppe,Rösti,Spätzli,Gnocchi,Ravioli,Dosenmais,Essiggurken,Cornichons,Oliven,Nüsse,Mandeln,Rosinen,Kakaopulver",
        "Gewürze und Saucen" to "Salz,Pfeffer,Paprika,Curry,Zimt,Muskat,Oregano,Streuwürze,Olivenöl,Rapsöl,Sonnenblumenöl,Essig,Balsamico,Senf,Mayonnaise,Ketchup,Sojasauce,Salatsauce,Meerrettich,Sambal",
        "Getränke" to "Mineralwasser,Süssgetränk,Cola,Eistee,Orangensaft,Apfelsaft,Sirup,Kaffee,Kaffeekapseln,Tee,Ovomaltine,Bier,Weisswein,Rotwein,Prosecco,Alkoholfreies Bier,Energydrink",
        "Süsses und Snacks" to "Schoggi,Guetzli,Chips,Salzstängeli,Erdnüsse,Gummibärli,Bonbons,Kaugummi,Waffeln,Biberli,Riegel,Popcorn,Cracker,Apéro-Gebäck",
        "Haushalt" to "WC-Papier,Haushaltpapier,Taschentücher,Servietten,Abwaschmittel,Geschirrspültabs,Klarspüler,Regeneriersalz,Waschmittel,Weichspüler,Putzmittel,Badreiniger,Schwämme,Putzlappen,Abfallsäcke,Alufolie,Frischhaltefolie,Backpapier,Gefrierbeutel,Kerzen,Zündhölzer,Batterien,Glühbirne,Rechaudkerzen,Kaffeefilter",
        "Hygiene" to "Zahnpasta,Zahnbürste,Zahnseide,Mundspülung,Duschgel,Shampoo,Conditioner,Seife,Deo,Hautcreme,Sonnencreme,Rasierklingen,Rasierschaum,Tampons,Binden,Wattestäbli,Wattepads,Pflaster,Haargel",
        "Baby und Tier" to "Windeln,Feuchttücher,Babynahrung,Schoppenmilch,Katzenfutter,Katzenstreu,Hundefutter,Vogelfutter",
    )

    val categories: List<String> = raw.map { it.first } + "Andere"

    val entries: List<Entry> = raw.flatMap { (category, names) ->
        names.split(",").map { Entry(it, category, pictures[it].orEmpty()) }
    }

    private fun fold(text: String) = text.trim().lowercase()
        .replace("ä", "a").replace("ö", "o").replace("ü", "u").replace("é", "e").replace("è", "e")

    /** Names starting with the query first. "ruebli" finds "Rüebli". */
    fun search(query: String): List<Entry> {
        val q = fold(query).replace("ue", "u").replace("ae", "a").replace("oe", "o")
        if (q.isEmpty()) return entries
        fun key(e: Entry) = fold(e.name).replace("ue", "u").replace("ae", "a").replace("oe", "o")
        return entries.filter { q in key(it) }.sortedByDescending { key(it).startsWith(q) }
    }

    fun exact(name: String): Entry? = entries.firstOrNull { fold(it.name) == fold(name) }
}
