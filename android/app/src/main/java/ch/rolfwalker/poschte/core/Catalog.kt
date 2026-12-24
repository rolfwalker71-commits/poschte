package ch.rolfwalker.poschte.core

data class Entry(val name: String, val category: String, val image: String)

object Catalog {
    /** Pictures in assets/artikel whose file name is not simply derived from the item name. */
    private val pictures = mapOf(
        "Rüebli" to "ruebli", "Äpfel" to "apfel", "Bananen" to "banane", "Tomaten" to "tomate",
        "Käse" to "kaese", "Härdöpfel" to "haerdoepfel", "WC-Papier" to "wcpapier",
    )

    /** The file name of an item's picture, the same rule as in scripts/artikel-bilder.py. */
    private fun picture(name: String): String = pictures[name] ?: name.lowercase()
        .replace("ä", "ae").replace("ö", "oe").replace("ü", "ue")
        .replace("é", "e").replace("è", "e").replace("î", "i")
        .replace(Regex("[^a-z0-9]+"), "_").trim('_')

    private val raw = listOf(
        "Früchte und Gemüse" to "Rüebli,Äpfel,Bananen,Tomaten,Gurke,Härdöpfel,Zwiebeln,Knoblauch,Peperoni,Zucchetti,Aubergine,Kopfsalat,Nüsslisalat,Eisbergsalat,Rucola,Spinat,Broccoli,Blumenkohl,Kohlrabi,Lauch,Sellerie,Fenchel,Randen,Radieschen,Kürbis,Süsskartoffeln,Champignons,Spargeln,Bohnen,Kefen,Mais,Avocado,Zitronen,Limetten,Orangen,Mandarinen,Grapefruit,Birnen,Trauben,Erdbeeren,Himbeeren,Heidelbeeren,Kirschen,Aprikosen,Pfirsiche,Nektarinen,Zwetschgen,Melone,Wassermelone,Ananas,Mango,Kiwi,Ingwer,Petersilie,Schnittlauch,Basilikum,Rhabarber,Wirz,Rotkabis,Weisskabis,Rosenkohl,Chicorée,Schalotten,Cherrytomaten,Frühlingszwiebeln,Chili,Chinakohl,Federkohl,Krautstiel,Pastinaken,Artischocken,Erbsen,Sprossen,Eierschwämmli,Steinpilze,Marroni,Rosmarin,Thymian,Koriander,Pfefferminze,Dill,Salbei,Brombeeren,Johannisbeeren,Stachelbeeren,Feigen,Datteln,Granatapfel,Papaya,Kokosnuss,Quitten,Pomelo",
        "Brot und Backwaren" to "Brot,Zopf,Ruchbrot,Vollkornbrot,Toastbrot,Baguette,Brötli,Weggli,Gipfeli,Laugenbrötli,Knäckebrot,Zwieback,Pizzateig,Kuchenteig,Blätterteig,Tortillas,Fladenbrot,Kuchen,Nussgipfel,Paniermehl,Burgerbrötli,Hotdogbrötli,Berliner,Donuts,Muffins,Wähe,Strudelteig,Pariserbrot,Dinkelbrot,Roggenbrot,Körnerbrot,Ciabatta,Focaccia",
        "Milchprodukte und Eier" to "Milch,Butter,Joghurt,Käse,Eier,Rahm,Sauerrahm,Crème fraîche,Quark,Hüttenkäse,Frischkäse,Mozzarella,Parmesan,Gruyère,Emmentaler,Appenzeller,Raclettekäse,Fonduemischung,Reibkäse,Feta,Mascarpone,Ricotta,Margarine,Buttermilch,Kaffeerahm,Pflanzendrink,Tofu,Halbrahm,Schlagrahm,Griechischer Joghurt,Skyr,Pudding,Tilsiter,Sbrinz,Vacherin,Camembert,Brie,Ziegenkäse,Blauschimmelkäse,Scheibenkäse,Laktosefreie Milch,Kondensmilch,Hafermilch",
        "Fleisch und Fisch" to "Poulet,Pouletbrust,Hackfleisch,Rindfleisch,Schweinefleisch,Kalbfleisch,Geschnetzeltes,Plätzli,Braten,Steak,Bratwurst,Cervelat,Wienerli,Salami,Schinken,Speck,Aufschnitt,Rohschinken,Bündnerfleisch,Fleischkäse,Lachs,Räucherlachs,Forelle,Crevetten,Fischstäbli,Thon,Truthahn,Lammfleisch,Pouletschenkel,Pouletflügeli,Cordon bleu,Fleischvogel,Hamburger,Kebab,Landjäger,Schüblig,Leberwurst,Muscheln,Tintenfisch,Sushi,Kotelett,Schnitzel,Entrecôte,Rindsfilet,Schweinsfilet,Siedfleisch,Ragout,Rippli",
        "Tiefkühlprodukte" to "Glace,Pizza,Pommes frites,Tiefkühlgemüse,Spinat tiefgekühlt,Tiefkühlfrüchte,Frühlingsrollen,Chicken Nuggets,Kroketten,Lasagne,Eiswürfel",
        "Vorrat" to "Teigwaren,Spaghetti,Penne,Hörnli,Reis,Risottoreis,Polenta,Couscous,Linsen,Kichererbsen,Mehl,Zucker,Puderzucker,Vanillezucker,Backpulver,Hefe,Haferflocken,Müesli,Cornflakes,Konfi,Honig,Nutella,Erdnussbutter,Pelati,Tomatenpüree,Tomatensauce,Pesto,Bouillon,Suppe,Rösti,Spätzli,Gnocchi,Ravioli,Dosenmais,Essiggurken,Cornichons,Oliven,Nüsse,Mandeln,Rosinen,Kakaopulver,Tagliatelle,Lasagneblätter,Quinoa,Bulgur,Griess,Maisstärke,Gelatine,Kokosmilch,Ahornsirup,Rohrzucker,Apfelmus,Dosenfrüchte,Kidneybohnen,Sauerkraut,Kapern,Chiasamen,Leinsamen,Sonnenblumenkerne,Kürbiskerne,Pinienkerne,Cashewnüsse,Haselnüsse,Kokosraspel,Marzipan,Kochschokolade,Nudeln,Fusilli,Farfalle,Rigatoni,Makkaroni,Tortellini,Cannelloni,Schoggi-Cornflakes,Honig-Cornflakes,Zimtflocken,Weizenkissen",
        "Gewürze und Saucen" to "Salz,Pfeffer,Paprika,Curry,Zimt,Muskat,Oregano,Streuwürze,Olivenöl,Rapsöl,Sonnenblumenöl,Essig,Balsamico,Senf,Mayonnaise,Ketchup,Sojasauce,Salatsauce,Meerrettich,Sambal,Kräutersalz,Flüssigwürze,Knoblauchpulver,Kurkuma,Chiliflocken,Kümmel,Lorbeerblätter,Gewürznelken,Chilisauce,Barbecuesauce,Currysauce,Tartarsauce,Hummus",
        "Getränke" to "Mineralwasser,Süssgetränk,Cola,Eistee,Orangensaft,Apfelsaft,Sirup,Kaffee,Kaffeekapseln,Tee,Ovomaltine,Bier,Weisswein,Rotwein,Prosecco,Alkoholfreies Bier,Energydrink,Stilles Wasser,Gemüsesaft,Smoothie,Apfelschorle,Most,Kaffeebohnen,Instantkaffee,Kräutertee,Gin,Wodka,Whisky,Rum,Likör,Rosé,Champagner,Aperitif,Grappa,Kirsch,Tequila,Cognac,Tonic,Panaché",
        "Süsses und Snacks" to "Schoggi,Guetzli,Chips,Salzstängeli,Erdnüsse,Gummibärli,Bonbons,Kaugummi,Waffeln,Biberli,Riegel,Popcorn,Cracker,Apéro-Gebäck,Pralinen,Schoggiriegel,Lutscher,Marshmallows,Lakritze,Reiswaffeln,Lebkuchen,Tiramisu,Raffaello",
        "Haushalt" to "WC-Papier,Haushaltpapier,Taschentücher,Servietten,Abwaschmittel,Geschirrspültabs,Klarspüler,Regeneriersalz,Waschmittel,Weichspüler,Putzmittel,Badreiniger,Schwämme,Putzlappen,Abfallsäcke,Alufolie,Frischhaltefolie,Backpapier,Gefrierbeutel,Kerzen,Zündhölzer,Batterien,Glühbirne,Rechaudkerzen,Kaffeefilter,WC-Reiniger,Fensterreiniger,Entkalker,Bodenreiniger,Staubsaugerbeutel,Gummihandschuhe,Zahnstocher,Trinkhalme,Geschenkpapier,Klebeband,Blumen,Grillkohle,Anzündwürfel,Besen,Kehrschaufel,Mopp,Putzeimer,Wäscheklammern,Wäscheständer,Kleiderbügel,Bettwäsche,Frottiertücher,Kissen,Regenschirm,Schnur",
        "Hygiene" to "Zahnpasta,Zahnbürste,Zahnseide,Mundspülung,Duschgel,Shampoo,Conditioner,Seife,Deo,Hautcreme,Sonnencreme,Rasierklingen,Rasierschaum,Tampons,Binden,Wattestäbli,Wattepads,Pflaster,Haargel,Handseife,Bodylotion,Lippenpomade,Nagellackentferner,Haarspray,Haargummi,Kondome,Desinfektionsmittel,Mückenspray,Vitamine,Kopfwehtabletten",
        "Baby und Tier" to "Windeln,Feuchttücher,Babynahrung,Schoppenmilch,Katzenfutter,Katzenstreu,Hundefutter,Vogelfutter,Nuggi,Schoppen,Katzensnacks,Hundeleckerli",
        "Geschirr und Küche" to "Teller,Suppenteller,Schüsseln,Tassen,Trinkgläser,Weingläser,Besteck,Gabeln,Löffel,Teelöffel,Tafelmesser,Küchenmesser,Schneidebrett,Kochtopf,Bratpfanne,Backform,Backblech,Sparschäler,Büchsenöffner,Korkenzieher,Schneebesen,Schöpfkelle,Raffel,Sieb,Messbecher,Küchenwaage,Vorratsdosen,Einmachgläser,Trinkflasche,Thermosflasche,Küchentücher,Topflappen,Tischtuch,Pappteller,Pappbecher,Einwegbesteck,Grillzange",
        "Elektronik und Technik" to "Ladekabel,Ladegerät,Powerbank,Kopfhörer,Ohrstöpsel,USB-Stick,Speicherkarte,HDMI-Kabel,Netzwerkkabel,Reiseadapter,Verlängerungskabel,Steckdosenleiste,Computermaus,Tastatur,Druckerpatronen,Akkus,Knopfzellen,Taschenlampe,Lautsprecher,Handyhülle,Schutzfolie,Fernbedienung,Wecker",
        "Werkzeug und Garten" to "Schrauben,Nägel,Dübel,Hammer,Schraubenzieher,Zange,Akkuschrauber,Massband,Leim,Sekundenkleber,Isolierband,Wandfarbe,Pinsel,Blumenerde,Samen,Dünger,Pflanzentopf,Gartenschere,Giesskanne,Gartenhandschuhe",
        "Büro und Hobby" to "Kugelschreiber,Bleistift,Filzstifte,Farbstifte,Notizheft,Schreibblock,Druckerpapier,Ordner,Couverts,Briefmarken,Schere,Leimstift,Radiergummi,Spitzer,Bastelpapier,Wasserfarben,Wolle,Nähzeug,Spielkarten,Puzzle,Buch,Zeitschrift,Zeitung,Ball,Velolicht,Velopumpe,Luftballons,Geburtstagskerzen,Geschenk,Grusskarte",
    )

    val categories: List<String> = raw.map { it.first } + "Andere"

    val entries: List<Entry> = raw.flatMap { (category, names) ->
        names.split(",").map { Entry(it, category, picture(it)) }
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
