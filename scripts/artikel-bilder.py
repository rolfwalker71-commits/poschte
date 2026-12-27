#!/usr/bin/env python3
"""Artikelbilder erzeugen: je 16 auf einem Bogen (Higgsfield CLI), zerschneiden, als WebP ablegen.

  python3 scripts/artikel-bilder.py plan                     was fehlt, wie viele Bögen
  python3 scripts/artikel-bilder.py erzeugen ORDNER [N ...]  Bögen holen (kostet Credits), vorhandene bleiben
  python3 scripts/artikel-bilder.py schneiden ORDNER         Bögen zerschneiden, Prüfblätter in ORDNER
  python3 scripts/artikel-bilder.py avatare BOGEN.png        Avatarbogen (5 x 4 Kreise) zerschneiden
Ein neuer Artikel: in Catalog.kt eintragen und unten beschreiben.
"""
import json, re, subprocess, sys, urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "android/app/src/main/assets/artikel"
CATALOG = ROOT / "android/app/src/main/java/ch/rolfwalker/poschte/core/Catalog.kt"
REFERENCE = ROOT / "mockups/bilder/stilreferenz.png"

# Name im Katalog = was gezeichnet werden soll (für den Bilddienst auf Englisch).
DESCRIPTIONS = dict(line.split("=", 1) for line in """
Zwiebeln=two yellow onions
Knoblauch=a garlic bulb with one loose clove
Peperoni=a red and a yellow bell pepper
Zucchetti=two zucchini
Aubergine=one aubergine
Kopfsalat=a head of butter lettuce
Nüsslisalat=a bunch of lamb's lettuce rosettes with small round leaves
Eisbergsalat=a tight pale green head of iceberg lettuce
Rucola=a bunch of rocket leaves with jagged edges
Spinat=a bunch of fresh spinach leaves
Broccoli=a head of broccoli
Blumenkohl=a head of cauliflower
Kohlrabi=a pale green kohlrabi bulb with leaves
Lauch=a leek
Sellerie=a knobbly celeriac root with leaves
Fenchel=a fennel bulb with fronds
Randen=two dark red beetroots
Radieschen=a bunch of red radishes
Kürbis=an orange pumpkin
Süsskartoffeln=two sweet potatoes, one cut showing orange flesh
Champignons=three white button mushrooms
Spargeln=a tied bundle of green asparagus
Bohnen=a handful of green beans
Kefen=flat green snow pea pods
Mais=a corn cob with husk
Avocado=a halved avocado with stone
Zitronen=two lemons, one cut
Limetten=two limes, one cut
Orangen=two oranges, one cut
Mandarinen=two mandarins, one partly peeled
Grapefruit=a halved pink grapefruit
Birnen=two pears
Trauben=a bunch of purple grapes
Erdbeeren=three strawberries
Himbeeren=a small pile of raspberries
Heidelbeeren=a small pile of blueberries
Kirschen=a cluster of red cherries with stems
Aprikosen=apricots, one halved
Pfirsiche=peaches with a leaf
Nektarinen=smooth red nectarines, one cut
Zwetschgen=dark blue plums
Melone=a cantaloupe melon with a slice
Wassermelone=a watermelon slice
Ananas=a pineapple
Mango=a mango with a cut cube pattern half
Kiwi=a kiwi and a halved kiwi
Ingwer=a ginger root
Petersilie=a bunch of parsley
Schnittlauch=a tied bunch of chives
Basilikum=a sprig of basil
Rhabarber=red rhubarb stalks
Wirz=a crinkly savoy cabbage
Rotkabis=a red cabbage
Weisskabis=a smooth white cabbage
Rosenkohl=a few brussels sprouts
Chicorée=two chicory heads
Schalotten=elongated reddish shallots
Ruchbrot=a rustic dark floured Swiss bread loaf
Vollkornbrot=a sliced wholegrain loaf with visible grains
Toastbrot=slices of white sandwich toast bread
Baguette=a baguette
Brötli=two round bread rolls
Weggli=a Swiss Weggli milk bun split into two rounded halves by one single deep straight groove
Gipfeli=a croissant
Laugenbrötli=a brown pretzel roll with salt crystals and a cross cut
Knäckebrot=stacked Scandinavian crispbread slices
Zwieback=twice baked rusk slices
Pizzateig=a rolled out raw pizza dough with a rolling pin
Kuchenteig=a ball of shortcrust pastry dough
Blätterteig=a partly unrolled sheet of puff pastry showing layers
Tortillas=a stack of flour tortillas
Fladenbrot=a round flatbread with sesame
Kuchen=a round cake with one slice cut out
Nussgipfel=a Swiss crescent pastry filled with nut paste and glazed
Paniermehl=a bowl of breadcrumbs
Rahm=a small carton of cream with a swirl of whipped cream
Sauerrahm=a cup of sour cream with a spoon
Crème fraîche=a small round tub of thick creme fraiche
Quark=a bowl of smooth white curd cheese
Hüttenkäse=a tub of grainy cottage cheese
Frischkäse=cream cheese spread with a knife
Mozzarella=a ball of mozzarella with a basil leaf
Parmesan=a wedge of parmesan
Gruyère=a wedge of dense pale yellow hard cheese with dark rind
Emmentaler=a wedge of cheese with large round holes
Appenzeller=a half wheel of cheese with brown rind
Raclettekäse=melting cheese in a small raclette pan
Fonduemischung=a red fondue pot with a fork and bread cube
Reibkäse=a pile of grated cheese
Feta=a white block of feta with olive
Mascarpone=a tub of mascarpone with a swirl
Ricotta=a basket-shaped ricotta
Margarine=a plastic tub of margarine
Buttermilch=a bottle of buttermilk
Kaffeerahm=tiny coffee creamer portion cups
Pflanzendrink=a drink carton with an oat ear pictogram
Tofu=a block of tofu with cubes
Poulet=a whole roast chicken
Pouletbrust=two raw chicken breast fillets
Hackfleisch=a mound of raw minced meat
Rindfleisch=a raw beef cut
Schweinefleisch=raw pork chops
Kalbfleisch=pale pink raw veal escalopes
Geschnetzeltes=thin raw meat strips
Plätzli=two thin flat meat escalopes
Braten=a tied roast joint
Steak=a grilled steak
Bratwurst=two pale Swiss veal bratwursts
Cervelat=a short thick Swiss cervelat sausage with crosswise cut ends
Wienerli=thin frankfurter sausages in a pair
Salami=a salami with slices
Schinken=slices of cooked ham
Speck=strips of bacon
Aufschnitt=a platter of assorted cold cut slices
Rohschinken=thin folded slices of cured raw ham
Bündnerfleisch=very thin slices of dark red air dried beef
Fleischkäse=a thick slice of Swiss meatloaf
Lachs=a raw salmon fillet
Räucherlachs=thin slices of smoked salmon with dill
Forelle=a whole trout
Crevetten=a few pink prawns
Fischstäbli=golden fish fingers
Thon=an open tin of tuna
Glace=ice cream scoops in a cone
Pizza=a whole pizza
Pommes frites=french fries in a paper cone
Tiefkühlgemüse=a frosty bag of mixed frozen vegetables
Spinat tiefgekühlt=frozen spinach cubes with frost crystals
Tiefkühlfrüchte=frozen berries with frost crystals
Frühlingsrollen=crispy spring rolls
Chicken Nuggets=chicken nuggets
Kroketten=potato croquettes
Lasagne=a portion of lasagne in a dish
Eiswürfel=ice cubes
Spaghetti=a bundle of dry spaghetti
Penne=a pile of dry penne
Hörnli=a pile of dry elbow macaroni
Reis=a bowl of white rice
Risottoreis=a cloth sack of short grain rice
Polenta=a bowl of yellow cornmeal with a wooden spoon
Couscous=a bowl of couscous with a mint leaf
Linsen=a bowl of brown lentils
Kichererbsen=a bowl of chickpeas
Mehl=a paper bag of flour with a wheat pictogram
Zucker=a plain blank sack of white sugar with sugar cubes, no writing
Puderzucker=a sieve dusting powdered sugar
Vanillezucker=a small blank paper sachet with white sugar, vanilla pods and a vanilla flower, no writing
Backpulver=a small blank paper sachet with a cake pictogram and a spoon of white powder, no writing
Hefe=a cube of fresh yeast in foil
Haferflocken=a bowl of rolled oats with an oat ear
Müesli=a bowl of muesli with fruit
Cornflakes=a bowl of cornflakes with milk splash
Konfi=a jam jar with a strawberry
Honig=a honey jar with a wooden dipper
Nutella=a jar of chocolate hazelnut spread with hazelnuts, no logo
Erdnussbutter=a jar of peanut butter with peanuts
Pelati=an open tin of whole peeled tomatoes
Tomatenpüree=a squeezed tube of tomato paste
Tomatensauce=a jar of tomato sauce
Pesto=a jar of green pesto with basil
Bouillon=bouillon stock cubes
Suppe=a bowl of steaming soup
Rösti=a golden fried grated potato cake in a pan
Spätzli=a bowl of irregular egg noodles spaetzle
Gnocchi=ridged potato gnocchi
Ravioli=square ravioli
Dosenmais=an open tin of sweetcorn kernels
Essiggurken=a jar of pickled gherkins
Cornichons=a few tiny pickled cucumbers
Oliven=green and black olives
Nüsse=mixed walnuts and hazelnuts
Mandeln=almonds
Rosinen=a pile of raisins
Kakaopulver=a tin of cocoa powder with a cocoa pod
Salz=a salt shaker
Pfeffer=a pepper mill with peppercorns
Paprika=a spoon of red paprika powder with a dried pepper
Curry=a bowl of yellow curry powder
Zimt=cinnamon sticks
Muskat=nutmeg seeds with a small grater
Oregano=a dried oregano sprig
Streuwürze=a yellow seasoning shaker with herbs
Olivenöl=a dark bottle of olive oil with olives
Rapsöl=a bottle of oil with a yellow rapeseed flower
Sonnenblumenöl=a bottle of oil with a sunflower
Essig=a clear vinegar bottle
Balsamico=a small bulbous bottle of dark balsamic vinegar
Senf=a tube of mustard
Mayonnaise=a tube of mayonnaise with an egg pictogram
Ketchup=a ketchup bottle with a tomato pictogram
Sojasauce=a small soy sauce bottle
Salatsauce=a bottle of creamy salad dressing with a lettuce leaf
Meerrettich=a horseradish root
Sambal=a small jar of red chilli paste with chillies
Mineralwasser=a bottle of sparkling water with a glass
Süssgetränk=a bottle of orange lemonade
Cola=a glass bottle of dark cola, no logo
Eistee=a glass of iced tea with lemon slice and ice
Orangensaft=a carton of juice with an orange pictogram and glass
Apfelsaft=a bottle of apple juice with an apple
Sirup=a bottle of red fruit syrup with raspberries
Kaffeekapseln=colourful coffee capsules
Tee=a tea cup with a tea bag
Ovomaltine=a mug of malted chocolate drink with a barley ear, no logo
Bier=a beer bottle and a glass of beer
Weisswein=a bottle and glass of white wine
Rotwein=a bottle and glass of red wine
Prosecco=a sparkling wine bottle with a flute glass
Alkoholfreies Bier=a blue beer bottle with a wheat ear
Energydrink=a slim energy drink can with a lightning bolt, no logo
Guetzli=assorted Swiss biscuits
Chips=potato chips spilling from a bag
Salzstängeli=a bundle of salted pretzel sticks
Erdnüsse=peanuts in shells
Gummibärli=colourful gummy bears
Bonbons=wrapped hard candies
Kaugummi=chewing gum sticks and pellets
Waffeln=wafer biscuits
Biberli=two Swiss Appenzeller gingerbread squares
Riegel=a cereal bar half unwrapped
Popcorn=a striped box of popcorn
Cracker=salty crackers
Apéro-Gebäck=assorted small savoury puff pastry snacks
Haushaltpapier=a roll of kitchen paper towel with a loose sheet
Taschentücher=a pack of paper handkerchiefs
Servietten=folded paper napkins
Abwaschmittel=a bottle of dish soap with bubbles
Geschirrspültabs=dishwasher tablets
Klarspüler=a small blue rinse aid bottle with a sparkling glass
Regeneriersalz=a bag of coarse dishwasher salt
Waschmittel=a laundry detergent bottle with a folded shirt
Weichspüler=a pink fabric softener bottle with a flower
Putzmittel=a cleaning spray bottle
Badreiniger=a bathroom cleaner spray with a small bathtub
Schwämme=two kitchen sponges
Putzlappen=folded cleaning cloths
Abfallsäcke=a roll of bin bags
Alufolie=a roll of aluminium foil
Frischhaltefolie=a box of clear cling film
Backpapier=a roll of brown baking paper
Gefrierbeutel=transparent freezer bags
Kerzen=two lit candles
Zündhölzer=a matchbox with matches
Batterien=two plain unlabelled batteries, only a plus sign, no writing
Glühbirne=a light bulb
Rechaudkerzen=tealight candles
Kaffeefilter=paper coffee filters
Zahnpasta=a tube of toothpaste
Zahnbürste=a toothbrush
Zahnseide=a dental floss dispenser with a strand
Mundspülung=a bottle of mouthwash
Duschgel=a shower gel bottle with water drops
Shampoo=a shampoo bottle with foam
Conditioner=a tall squeeze bottle of hair conditioner with a lock of hair
Seife=a bar of soap with bubbles
Deo=a roll-on deodorant
Hautcreme=a round tin of skin cream
Sonnencreme=a sunscreen tube with a sun
Rasierklingen=a razor with spare blades
Rasierschaum=a can of shaving foam with foam
Tampons=tampons with a small box
Binden=wrapped sanitary pads
Wattestäbli=cotton swabs
Wattepads=a stack of round cotton pads
Pflaster=adhesive plasters
Haargel=a jar of hair gel with a comb
Windeln=a stack of baby diapers
Feuchttücher=a pack of wet wipes
Babynahrung=a baby food jar with a small spoon
Schoppenmilch=a baby bottle with milk
Katzenfutter=a cat food bowl and tin with a cat pictogram
Katzenstreu=a litter tray with a scoop
Hundefutter=a dog food bowl with a bone
Vogelfutter=a bowl of bird seed with a small bird
""".strip().splitlines())


# Zweite Runde (05.12.2026): eigene Bögen nach den bisherigen, damit deren Aufteilung bleibt.
MORE = dict(line.split("=", 1) for line in """
Cherrytomaten=cherry tomatoes on a vine
Frühlingszwiebeln=a bunch of spring onions
Chili=two red chilli peppers
Chinakohl=an elongated napa cabbage
Federkohl=curly kale leaves
Krautstiel=swiss chard with broad white stalks
Pastinaken=two parsnips
Artischocken=two green artichokes
Erbsen=an open pea pod with green peas
Sprossen=a small tray of bean sprouts
Eierschwämmli=golden chanterelle mushrooms
Steinpilze=two porcini mushrooms
Marroni=sweet chestnuts, one opened
Rosmarin=a sprig of rosemary
Thymian=a small bunch of thyme
Koriander=a bunch of fresh coriander
Pfefferminze=a sprig of peppermint
Dill=a bunch of dill
Salbei=a sprig of sage leaves
Brombeeren=blackberries
Johannisbeeren=redcurrants on stems
Stachelbeeren=green gooseberries
Feigen=figs, one halved
Datteln=a few dried dates
Granatapfel=a pomegranate, partly opened
Papaya=a halved papaya
Kokosnuss=a coconut, one half open
Quitten=two yellow quinces
Burgerbrötli=sesame burger buns
Hotdogbrötli=long soft hot dog rolls
Berliner=a sugar dusted jam doughnut without hole
Donuts=two glazed ring doughnuts
Muffins=two muffins in paper cases
Wähe=a Swiss open fruit tart with plum slices
Strudelteig=very thin sheets of filo pastry
Pariserbrot=a long thick white crusty loaf
Halbrahm=a small light blue cream bottle
Schlagrahm=a spray can of whipped cream with a swirl
Griechischer Joghurt=a bowl of thick greek yogurt with a honey drizzle
Skyr=a tall cup of skyr with blueberries on top
Pudding=a chocolate pudding with cream
Tilsiter=a block of semi hard cheese with small holes and orange rind
Sbrinz=thin curled shavings of very hard cheese
Vacherin=a soft cheese in a round wooden box
Camembert=a round camembert with a wedge cut out
Brie=a long wedge of brie
Ziegenkäse=a log of goat cheese with slices
Blauschimmelkäse=a wedge of blue veined cheese
Scheibenkäse=a stack of square cheese slices
Laktosefreie Milch=a milk bottle with a green check mark pictogram
Truthahn=slices of cooked turkey breast
Lammfleisch=a rack of lamb chops
Pouletschenkel=two raw chicken legs
Pouletflügeli=roasted chicken wings
Cordon bleu=a breaded cutlet cut open showing ham and melting cheese
Fleischvogel=beef roulades tied with string
Hamburger=two raw burger patties
Kebab=sliced doner meat in a flatbread
Landjäger=a pair of flat dark dried sausages
Schüblig=one big curved reddish boiled sausage
Leberwurst=a liver sausage with spread on bread
Muscheln=open mussels
Tintenfisch=squid rings
Sushi=a few sushi rolls and nigiri
Tagliatelle=nests of dry tagliatelle
Lasagneblätter=flat dry lasagne sheets
Quinoa=a bowl of quinoa grains
Bulgur=a wooden scoop of bulgur
Griess=a bowl of fine semolina
Maisstärke=a small blank carton of white cornstarch with a corn pictogram
Gelatine=thin transparent gelatine leaves
Kokosmilch=an open tin of coconut milk with a coconut piece
Ahornsirup=a bottle of maple syrup with a maple leaf
Rohrzucker=a bowl of brown cane sugar
Apfelmus=a jar of apple sauce with an apple
Dosenfrüchte=an open tin of peach halves
Kidneybohnen=a bowl of red kidney beans
Sauerkraut=a bowl of sauerkraut
Kapern=a small jar of capers
Chiasamen=a spoon of chia seeds
Leinsamen=a bowl of brown linseeds
Sonnenblumenkerne=sunflower seeds
Kürbiskerne=green pumpkin seeds
Pinienkerne=pine nuts
Cashewnüsse=cashew nuts
Haselnüsse=whole hazelnuts with husk leaves
Kokosraspel=a bowl of coconut flakes
Marzipan=a block of marzipan with a small marzipan carrot
Kochschokolade=a broken bar of dark baking chocolate
Kräutersalz=a small jar of salt with green herb flecks
Flüssigwürze=a small dark bottle of liquid seasoning with a herb pictogram, no logo
Knoblauchpulver=a spice jar with a garlic pictogram
Kurkuma=turmeric root and orange yellow powder
Chiliflocken=a small bowl of dried chilli flakes
Kümmel=a spoon of caraway seeds
Lorbeerblätter=dried bay leaves
Gewürznelken=cloves
Chilisauce=a slim bottle of red chilli sauce with a chilli
Barbecuesauce=a bottle of brown barbecue sauce with a flame pictogram
Currysauce=a jar of yellow curry sauce
Tartarsauce=a small bowl of tartar sauce with herbs
Hummus=a bowl of hummus with chickpeas
Stilles Wasser=a still water bottle with a drop pictogram
Gemüsesaft=a glass bottle of red vegetable juice with a carrot and celery
Smoothie=a smoothie bottle with strawberries and banana
Apfelschorle=a glass of sparkling apple drink with an apple slice
Most=a bottle of cider and a glass, pear beside it
Kaffeebohnen=a pile of roasted coffee beans
Instantkaffee=a jar of instant coffee granules
Kräutertee=a glass cup of herbal tea with fresh leaves
Gin=a clear gin bottle with juniper berries
Wodka=a frosted clear spirit bottle with a blank label and a snowflake pictogram, no writing
Whisky=a whisky bottle and tumbler
Rum=an amber rum bottle with a sugar cane
Likör=a rounded bottle of red cherry liqueur with a cherry pictogram and a small glass, blank label, no writing
Pralinen=an open box of assorted chocolates
Schoggiriegel=a chocolate bar snack half unwrapped, no logo
Lutscher=two swirl lollipops
Marshmallows=pink and white marshmallows
Lakritze=black liquorice wheels
Reiswaffeln=a stack of puffed rice cakes
Lebkuchen=a heart shaped gingerbread
Tiramisu=a portion of tiramisu
WC-Reiniger=a toilet cleaner bottle with angled neck
Fensterreiniger=a spray bottle with a window pictogram and squeegee
Entkalker=a bottle of descaler beside a kettle
Bodenreiniger=a floor cleaner bottle with a mop
Staubsaugerbeutel=vacuum cleaner bags
Gummihandschuhe=yellow rubber cleaning gloves
Zahnstocher=a holder with toothpicks
Trinkhalme=striped paper drinking straws
Geschenkpapier=rolls of colourful wrapping paper
Klebeband=a roll of adhesive tape
Blumen=a bouquet of colourful flowers
Grillkohle=charcoal briquettes beside a blank paper bag
Anzündwürfel=white firelighter cubes with a small flame
Handseife=a pump dispenser of liquid hand soap
Bodylotion=a tall body lotion bottle
Lippenpomade=an open lip balm stick
Nagellackentferner=a nail polish remover bottle with a cotton pad
Haarspray=a hairspray can with mist
Haargummi=colourful elastic hair ties
Kondome=a few square foil condom packets, discreet
Desinfektionsmittel=a hand sanitiser bottle with a shield pictogram
Mückenspray=an insect repellent spray with a crossed mosquito pictogram
Vitamine=a vitamin bottle with orange tablets
Kopfwehtabletten=a blister strip of white tablets
Nuggi=a baby pacifier
Schoppen=an empty baby bottle
Katzensnacks=small fish shaped cat treats
Hundeleckerli=bone shaped dog biscuits
""".strip().splitlines())


# Dritte Runde: Geschirr, Haushalt, Technik, Werkzeug, Büro.
THIRD = dict(line.split("=", 1) for line in """
Teller=a stack of white dinner plates
Suppenteller=a deep soup plate
Schüsseln=nested colourful mixing bowls
Tassen=two coffee mugs
Trinkgläser=two clear drinking glasses
Weingläser=two empty wine glasses
Besteck=a fork, knife and spoon side by side
Gabeln=three forks
Löffel=three tablespoons
Teelöffel=small teaspoons beside a tiny cup
Tafelmesser=three table knives
Küchenmesser=a chef's knife
Schneidebrett=a wooden cutting board
Kochtopf=a cooking pot with lid
Bratpfanne=a frying pan
Backform=a round springform cake tin
Backblech=an empty baking tray
Sparschäler=a vegetable peeler
Büchsenöffner=a tin opener
Korkenzieher=a corkscrew
Schneebesen=a wire whisk
Schöpfkelle=a soup ladle
Raffel=a four sided box grater
Sieb=a kitchen colander
Messbecher=a transparent measuring jug with line marks only
Küchenwaage=a flat kitchen scale without digits
Vorratsdosen=stacked food storage boxes with lids
Einmachgläser=empty preserving jars with clip lids
Trinkflasche=a reusable sports water bottle
Thermosflasche=a thermos flask with cup lid
Küchentücher=folded checked tea towels
Topflappen=two quilted potholders
Tischtuch=a folded checked tablecloth
Pappteller=a stack of paper party plates
Pappbecher=paper cups
Einwegbesteck=wooden disposable cutlery
Grillzange=barbecue tongs
Besen=a household broom
Kehrschaufel=a dustpan with hand brush
Mopp=a floor mop
Putzeimer=a cleaning bucket
Wäscheklammern=colourful clothes pegs
Wäscheständer=a folding clothes drying rack with a towel
Kleiderbügel=clothes hangers
Bettwäsche=folded bed linen with a pillow
Frottiertücher=a stack of folded bath towels
Kissen=a soft cushion
Regenschirm=an open umbrella
Schnur=a ball of string
Ladekabel=a coiled phone charging cable
Ladegerät=a small white wall charger plug
Powerbank=a portable power bank with cable
Kopfhörer=over ear headphones
Ohrstöpsel=wireless earbuds with their case
USB-Stick=a USB flash drive
Speicherkarte=a micro SD memory card with adapter
HDMI-Kabel=a coiled black HDMI cable
Netzwerkkabel=a coiled network cable with clear plug
Reiseadapter=a travel plug adapter
Verlängerungskabel=an orange extension cord reel
Steckdosenleiste=a power strip with several sockets
Computermaus=a computer mouse
Tastatur=a computer keyboard with blank keys
Druckerpatronen=printer ink cartridges
Akkus=rechargeable batteries in a charger
Knopfzellen=small round button cell batteries
Taschenlampe=a torch with a light beam
Lautsprecher=a small portable bluetooth speaker
Handyhülle=a smartphone case
Schutzfolie=a screen protector sheet over a phone
Fernbedienung=a television remote control without letters
Wecker=a twin bell alarm clock without numbers
Schrauben=a few screws
Nägel=a few nails
Dübel=wall plugs
Hammer=a claw hammer
Schraubenzieher=two screwdrivers
Zange=combination pliers
Akkuschrauber=a cordless drill driver
Massband=a retractable tape measure without numbers
Leim=a bottle of white glue
Sekundenkleber=a tiny tube of super glue
Isolierband=rolls of coloured insulating tape
Wandfarbe=an open paint tin with a drip
Pinsel=two paint brushes
Blumenerde=a plain sack of potting soil with a leaf pictogram
Samen=seed packets with flower pictures and a few seeds
Dünger=a fertiliser bottle with a plant pictogram
Pflanzentopf=a terracotta flower pot with a seedling
Gartenschere=pruning shears
Giesskanne=a watering can
Gartenhandschuhe=a pair of gardening gloves
Kugelschreiber=two ballpoint pens
Bleistift=two pencils
Filzstifte=a set of felt tip pens
Farbstifte=coloured pencils in a fan
Notizheft=a closed notebook with elastic band
Schreibblock=a lined writing pad
Druckerpapier=a ream of white paper
Ordner=a lever arch file binder
Couverts=white envelopes
Briefmarken=a few postage stamps without numbers
Schere=a pair of scissors
Leimstift=a glue stick
Radiergummi=an eraser
Spitzer=a pencil sharpener with shavings
Bastelpapier=sheets of coloured craft paper
Wasserfarben=a watercolour paint box with brush
Wolle=balls of wool with knitting needles
Nähzeug=sewing thread spools with needle
Spielkarten=a fan of playing cards with only suit symbols
Puzzle=a few jigsaw puzzle pieces
Buch=a closed hardcover book
Zeitschrift=a magazine with picture cover
Zeitung=a folded newspaper with grey lines instead of text
Ball=a colourful play ball
Velolicht=a bicycle light
Velopumpe=a bicycle floor pump
Luftballons=colourful party balloons
Geburtstagskerzen=small striped birthday candles in a cupcake
Geschenk=a wrapped gift box with ribbon
Grusskarte=a greeting card with a heart
""".strip().splitlines())


# Später ergänzte Artikel: eigene Bögen ganz am Ende, damit die Nummern bleiben.
FOURTH = dict(line.split("=", 1) for line in """
Rosé=a wine bottle with pink rose wine and a filled wine glass, blank label
Champagner=a champagne bottle with gold foil neck and a champagne flute, blank label
Aperitif=a large round wine glass with orange-red spritz, ice cubes, an orange slice and a straw
Grappa=a tall slim clear glass bottle with a small bunch of grapes, blank label
Kirsch=a clear square schnapps bottle with two red cherries and a tiny shot glass, blank label
Tequila=a stubby bottle of golden tequila with a lime wedge and a salt-rimmed shot glass, blank label
Cognac=a bulbous brown cognac bottle with a snifter glass, blank label
Tonic=a small clear bottle of sparkling tonic water with a glass, bubbles and a lime slice, blank label
Panaché=a tall glass of pale cloudy shandy beer with foam and a lemon slice
""".strip().splitlines())


# Fünfte Runde (23.12.2026): Teigwaren, Brotsorten und einzelne Artikel.
FIFTH = dict(line.split("=", 1) for line in """
Nudeln=a loose nest of dry egg noodles
Fusilli=a pile of dry spiral fusilli pasta
Farfalle=a pile of dry bow tie farfalle pasta
Rigatoni=a pile of dry large ridged rigatoni tubes
Makkaroni=a pile of dry short macaroni tubes
Tortellini=a pile of filled ring shaped tortellini
Cannelloni=a few large dry cannelloni tubes
Pomelo=a large pale green pomelo with a thick peel, one cut open showing pale yellow segments
Raffaello=three round white coconut confections with an almond, one in a gold wrapper, no writing
Kondensmilch=a small open tin of condensed milk with a spoon dripping creamy milk, blank label
Hafermilch=a drink carton with an oat ear pictogram and a glass of oat milk, blank label
Dinkelbrot=a rustic spelt bread loaf with a cut slice and a spelt ear
Roggenbrot=a dark rye bread loaf with a cut slice showing dense crumb
Körnerbrot=a seeded bread loaf with sunflower and sesame seeds on the crust, one slice cut
Ciabatta=a flat floury Italian ciabatta loaf
Focaccia=a rectangular focaccia with olive oil, rosemary and cherry tomatoes
Kotelett=two raw pork chops on the bone
Schnitzel=a golden breaded schnitzel with a lemon wedge
Entrecôte=a raw marbled beef entrecote steak
Rindsfilet=a thick raw beef tenderloin medallion
Schweinsfilet=a raw pork tenderloin
Siedfleisch=a piece of boiled beef with carrot and leek
Ragout=a bowl of raw diced stewing meat cubes
Rippli=a rack of glazed pork spare ribs
Schoggi-Cornflakes=a bowl of chocolate coated brown cornflakes with a spoon
Honig-Cornflakes=a bowl of golden honey glazed cornflakes with a honey dipper
Zimtflocken=a bowl of cinnamon dusted square cereal flakes with a cinnamon stick
Weizenkissen=a bowl of filled pillow shaped breakfast cereal with a chocolate cream filling peeking out
""".strip().splitlines())

# Sechste Runde (24.12.2026): Sortiment nach Migros/Coop ergänzt.
SIXTH = dict(line.split("=", 1) for line in """
Pak Choi=two heads of pak choi
Radicchio=a round red radicchio head
Endivien=a head of curly endive
Lollo rosso=a head of red lollo rosso lettuce
Butternut=a butternut squash, one half cut
Jalapeños=three green jalapeno peppers
Zitronengras=stalks of lemongrass
Stangensellerie=a bunch of celery stalks with leaves
Kaki=two orange persimmons
Litschi=a few lychees, one peeled
Passionsfrucht=a halved passion fruit
Cranberries=a small pile of fresh cranberries
Clementinen=two clementines with leaves
Blutorangen=two blood oranges, one cut showing dark red flesh
Dörrfrüchte=a mix of dried apricots, prunes and apple rings
Austernpilze=a cluster of oyster mushrooms
Shiitake=two shiitake mushrooms
Salatmischung=a bowl of mixed salad leaves
Spitzkabis=a pointed cabbage
Bärlauch=a bunch of wild garlic leaves
Kresse=a small pot of garden cress
Rispentomaten=four tomatoes on a vine
Snackgurken=three small mini cucumbers
Bundrüebli=a bunch of carrots with green tops
Zuckermais=a corn cob without husk, bright yellow
Kartoffeln=a few potatoes, one cut
Majoran=a sprig of marjoram
Estragon=a sprig of tarragon
Mehrkornbrot=a loaf of multigrain bread with seeds
Sonnenblumenbrot=a bread loaf covered with sunflower seeds
Nussbrot=a walnut bread loaf cut, with walnuts
Pitabrot=a pita bread with a pocket
Wraps=rolled up wraps cut in half showing filling
Naan=a naan flatbread
Brezel=a large soft pretzel with salt
Mandelgipfeli=a croissant with sliced almonds and sugar
Schoggigipfeli=a croissant with chocolate filling showing
Zimtschnecken=two cinnamon rolls with glaze
Meringues=white meringue pieces with a swirl
Brownies=two chocolate brownie squares
Cake=a loaf cake with a slice cut
Biskuit=a light sponge cake round
Löffelbiskuits=a few ladyfinger biscuits
Backmischung=a blank baking mix box with a cake pictogram, no writing
Crêpes=a folded crepe with sugar
Tortenboden=a round flan base with a fluted edge
Grittibänz=a Swiss bread man figure with raisin eyes
Mohnbrötchen=a roll with poppy seeds
Sandwichbrot=a square sliced sandwich loaf
Vollmilch=a milk glass bottle with milk glass
Fruchtjoghurt=a small cup of strawberry yogurt with a strawberry, no logo
Naturejoghurt=a cup of plain yogurt with a spoon
Gouda=a wedge of yellow gouda with wax rind
Halloumi=slices of grilled halloumi
Burrata=a burrata ball cut open showing cream
Grana Padano=a wedge of hard grana cheese with rind
Pecorino=a small wheel of pecorino cheese
Tête de Moine=a Tete de Moine cheese cylinder with rosette curls
Gorgonzola=a wedge of gorgonzola with blue veins
Schmelzkäse=triangular processed cheese portions in foil, no logo
Bocconcini=small mozzarella balls in a bowl
Vanillesauce=a jug of vanilla sauce with a vanilla pod
Milchreis=a bowl of rice pudding with cinnamon
Schoggimilch=a bottle of chocolate milk with a glass
Sojadrink=a soy drink carton with soybeans
Mandeldrink=an almond drink carton with almonds
Magerquark=a tub of low fat quark with a spoon
Kefir=a bottle of kefir
Vegi-Burger=a plant based burger patty with a leaf
Seitan=sliced seitan pieces
Eigelb=an egg yolk in a half eggshell
Kräuterbutter=a roll of herb butter with a slice
Bratcrème=a small carton of cooking cream
Schabziger=a green cone of herb cheese
Entenbrust=a duck breast with scored skin
Ossobuco=veal shank cross slices
Kalbsbratwurst=a pale grilled veal bratwurst
Merguez=thin red sausages
Speckwürfeli=diced bacon
Bauchspeck=a slab of belly bacon slices
Mortadella=slices of mortadella with pistachios
Gulasch=raw stewing beef cubes
Fleischbällchen=meatballs in a pan
Grillspiess=a skewer of meat and peppers
Beinschinken=a ham on the bone with slices
Lachsfilet=a salmon fillet
Egli=perch fillets
Zander=a pikeperch fillet
Dorade=a whole sea bream
Wolfsbarsch=a whole sea bass
Seelachs=a pollock fillet
Kabeljau=a cod fillet
Sardinen=a tin of sardines opened, blank
Anchovis=a small jar of anchovy fillets
Heringe=a pair of herrings
Garnelen=large peeled prawns
Meeresfrüchte=a mix of seafood, mussels, prawns and squid rings
Felchen=a whole whitefish
Pouletspiess=a chicken skewer with grill marks
Rollschinken=a rolled cooked ham with slices
Kaninchen=a raw rabbit saddle
Wurstsalat=a plate of Swiss sausage salad with onion rings
Rahmspinat=a block of creamed spinach
Wok-Gemüse=a bag of mixed stir fry vegetables
Glacestängel=two ice cream bars on sticks, one bitten
Sorbet=two scoops of fruit sorbet in a cup
Eisbecher=a sundae cup with ice cream and sauce
Fischknusperli=breaded crispy fish pieces
Tiefkühlbeeren=a bowl of frozen mixed berries with frost
Tiefkühlpizza=a blank frozen pizza box with a pizza on it, no writing
Eiscreme=a tub of vanilla ice cream with a scoop
Basmatireis=a bowl of long grain basmati rice
Jasminreis=a bowl of jasmine rice
Vollkornreis=a bowl of brown rice
Reisnudeln=a nest of thin rice noodles
Glasnudeln=a nest of glass noodles
Vollkornteigwaren=whole wheat penne pasta
Weissmehl=a blank paper flour bag with a wheat ear pictogram, no writing
Dinkelmehl=a bowl of spelt flour with a spelt ear
Vollkornmehl=a bowl of wholemeal flour with a wheat ear
Zopfmehl=a bag of flour with a braided loaf pictogram, no writing
Natron=a small box of baking soda
Trockenhefe=small sachets of dry yeast
Puddingpulver=a blank sachet of pudding powder with a pudding pictogram
Tortenguss=a sachet of clear cake glaze with a cake with berries pictogram
Zuckerguss=a bowl of white icing with a spoon
Schokoladentropfen=a pile of chocolate chips
Backkakao=a small tin of cocoa powder, no logo
Gemahlene Mandeln=a bowl of ground almonds
Mandelstifte=a bowl of slivered almonds
Baumnüsse=walnuts, one cracked open
Pistazien=pistachios in shells
Pecannüsse=pecan nuts
Nussmischung=a bowl of mixed nuts
Paranüsse=brazil nuts
Getrocknete Cranberries=a bowl of dried cranberries
Dörrpflaumen=dried prunes
Getrocknete Aprikosen=dried apricots
Porridge=a bowl of porridge with berries
Granola=a bowl of crunchy granola with milk
Dinkelflocken=a bowl of spelt flakes
Hirse=a bowl of millet
Buchweizen=a bowl of buckwheat groats
Mandelmus=a jar of almond butter with almonds
Tahini=a jar of tahini paste with sesame seeds
Marmelade=a jar of orange marmalade with a spoon
Weisse Bohnen=a tin of white beans, open
Gehackte Tomaten=a tin of chopped tomatoes, open, with a tomato
Erbsen und Rüebli=a tin of peas and carrots, open
Bolognesesauce=a jar of bolognese sauce with a spoon, no label text
Pastasauce=a jar of red pasta sauce with basil, no label text
Fertigsuppe=a bowl of tomato soup with a packet beside it
Instant-Nudeln=a cup of instant noodles with chopsticks, no writing
Taco-Schalen=crisp taco shells with filling
Nori-Blätter=sheets of nori seaweed
Sushireis=a bowl of sticky sushi rice
Wasabi=a small mound of green wasabi paste
Sesam=a spoon of sesame seeds
Currypaste=a small jar of red curry paste
Antipasti=a bowl of grilled antipasti vegetables in oil
Getrocknete Tomaten=sun dried tomatoes in a small jar
Artischockenherzen=a jar of artichoke hearts
Silberzwiebeln=a jar of pickled pearl onions
Rotkohl im Glas=a jar of red cabbage
Randen im Glas=a jar of sliced pickled beetroot
Zimtstangen=a bundle of cinnamon sticks
Vanilleschote=two vanilla pods
Sternanis=star anise
Kardamom=cardamom pods
Safran=a pinch of saffron threads in a small dish
Italienische Kräuter=a jar of dried mixed Italian herbs
Grillgewürz=a small jar of red grill spice rub
Lebkuchengewürz=a small jar of brown gingerbread spice with a cinnamon stick
Zimtzucker=a small shaker of cinnamon sugar
Gemüsebouillon=a jar of vegetable stock powder with a spoon
Bratensauce=a gravy boat with brown sauce
Saucenbinder=a small shaker of sauce thickener powder
Weinessig=a bottle of red wine vinegar with a grape
Apfelessig=a bottle of cider vinegar with an apple
Worcestersauce=a small dark sauce bottle, no logo
Sriracha=a red chilli sauce bottle with a green cap, no logo
Aioli=a small bowl of garlic mayonnaise with garlic
Remoulade=a jar of remoulade sauce
Burgersauce=a squeeze bottle of pink burger sauce, no logo
Sweet-Chili-Sauce=a bottle of sweet chilli sauce with chilli
Teriyakisauce=a bottle of teriyaki sauce, no logo
Fischsauce=a small bottle of fish sauce with a fish pictogram
Sesamöl=a small dark bottle of sesame oil with sesame seeds
Kokosöl=a jar of white coconut oil with a coconut
Bratbutter=a block of clarified butter for frying
Erdnussöl=a bottle of peanut oil with peanuts
Salatdressing=a bottle of creamy salad dressing with a salad leaf, no logo
Ajvar=a jar of red pepper spread
Traubensaft=a bottle of purple grape juice with grapes
Multivitaminsaft=a bottle of multifruit juice with mixed fruits
Grapefruitsaft=a glass of pink grapefruit juice with a slice
Tomatensaft=a glass of tomato juice with a tomato
Zitronensaft=a small bottle of lemon juice with a lemon
Holunderblütensirup=a bottle of elderflower syrup with white blossoms
Zitronenlimonade=a bottle of lemonade with a lemon slice, no logo
Ginger Ale=a bottle of ginger ale with a ginger root
Kombucha=a glass bottle of kombucha
Eiskaffee=a tall glass of iced coffee with cream
Filterkaffee=a coffee pot with a cup
Espresso=a small espresso cup with crema
Kakao=a mug of cocoa with a cocoa pod
Schwarztee=a cup of black tea with a tea bag
Grüntee=a cup of green tea with leaves
Früchtetee=a glass teapot with fruit tea and fruit
Kamillentee=a cup of chamomile tea with chamomile flowers
Proteinshake=a shaker bottle with a protein shake
Schaumwein=a sparkling wine bottle with a cork and glass
Weissbier=a wheat beer glass and bottle
Lagerbier=a golden lager glass with foam
Sprudelwasser=a bottle of sparkling water with bubbles
Glühwein=a mug of mulled wine with an orange slice and cinnamon
Süssmost=a bottle of apple juice, cloudy, with apples
Radler=a glass of shandy with a lemon slice
Zartbitterschokolade=a bar of dark chocolate with a few squares broken off
Milchschokolade=a bar of milk chocolate with squares
Weisse Schokolade=a bar of white chocolate
Tortilla-Chips=a bowl of tortilla chips with salsa
Salzbrezeln=a pile of small salty pretzels
Studentenfutter=a bowl of trail mix with nuts and raisins
Müesliriegel=a cereal bar half unwrapped, no logo
Proteinriegel=a protein bar half unwrapped, no logo
Fruchtschnitten=a fruit bar cut open
Hustenbonbons=wrapped herbal sweets in a small pile
Pfefferminzbonbons=white round mint sweets
Zuckerstangen=striped candy canes
Mousse au Chocolat=a glass of chocolate mousse
Panna cotta=a panna cotta with berry sauce
Eclairs=two chocolate eclairs
Butterguetzli=a few shaped butter biscuits
Läckerli=square Basler Laeckerli gingerbread with white glaze
Zimtsterne=star shaped cinnamon biscuits with white glaze
Mailänderli=lemon butter biscuits in shapes
Nachos=a plate of nachos with melted cheese
Erdnussflips=a bowl of puffed peanut corn snack
Schoggihase=a hollow chocolate bunny in foil
Samichlaus=a chocolate Santa Claus figure in red foil
Waschpulver=a blank washing powder box with a laundry pictogram, no writing
Flüssigwaschmittel=a laundry detergent bottle with a measuring cap
Fleckenentferner=a stain remover spray bottle with a shirt
Allzweckreiniger=a spray bottle of all purpose cleaner with a sponge
Backofenreiniger=a spray bottle of oven cleaner with an oven pictogram
Rohrreiniger=a bottle of drain cleaner with a pipe pictogram
Lufterfrischer=an air freshener spray with a flower
Duftkerzen=a scented candle in a glass jar
Insektenspray=a bug spray can with a crossed insect pictogram
Kehrichtsäcke=a roll of white rubbish bags, with a blank tag
Bioabfallsäcke=a roll of green compostable bio waste bags
Teelichter=a handful of tea light candles
Feuerzeug=a pocket lighter with a flame
LED-Lampe=a LED bulb
Mikrofasertuch=folded microfibre cloths
Spülbürste=a dish brush
Schuhcreme=a small tin of shoe polish with a brush
Tragtasche=a paper shopping bag with handles
Frischhaltedosen=stacked plastic food storage boxes with lids
Tischsets=two woven place mats
Staubwedel=a feather duster
Mottenschutz=a cedar wood moth repellent block with a moth pictogram
Raumspray=a room spray can with flowers
Feuchtes WC-Papier=a pack of moist toilet tissue with a drop pictogram
Interdentalbürstchen=small interdental brushes
Kinderzahnpasta=a small toothpaste tube with a smiley and toothbrush
Haarbürste=a paddle hairbrush
Kamm=a black comb
Haarfarbe=a hair colour box with a woman's hair swatch, no text
Haarkur=a hair mask jar
Parfüm=a perfume bottle with spray, no logo
Rasierer=a razor with a handle
Gesichtscreme=a jar of face cream
Reinigungsmilch=a bottle of cleansing milk with a cotton pad
Gesichtsmaske=a sheet face mask in a pouch
Handcreme=a tube of hand cream
Fusscreme=a tube of foot cream with a foot pictogram
Badezusatz=a bottle of bubble bath with bubbles
Ohrstäbchen=cotton buds in a small box
Slipeinlagen=a pack of panty liners
Nagelschere=a small nail scissors
Nagelfeile=a nail file
Pinzette=a pair of tweezers
Fieberthermometer=a digital fever thermometer
Salbe=a tube of ointment, blank
Halsschmerztabletten=a blister of lozenges with a throat pictogram
Hustensirup=a bottle of cough syrup with a spoon
Nasenspray=a small nasal spray bottle
After Sun=a tube of after sun lotion with a sun pictogram
Wärmepflaster=a heat patch pad
Schmerztabletten=a blister strip of pills with a plus pictogram
Make-up=a make up compact and a brush
Mascara=a mascara tube with a wand
Lippenstift=a red lipstick
Abschminkpads=a stack of cotton make up remover pads
Deospray=a deodorant spray can
Damenbinden=a pack of sanitary pads
Babybrei=a jar of baby puree with a spoon
Babycreme=a tube of baby cream with a teddy
Babyshampoo=a baby shampoo bottle with a duck
Beissring=a baby teething ring
Katzenfutter Nass=a tin of wet cat food with a cat pictogram, blank
Trockenfutter=a blank bowl of dry pet kibble
Kauknochen=a rawhide chew bone
Fischfutter=a small tin of fish flakes with a fish
Kaninchenfutter=a bowl of rabbit pellets with a carrot
Heu=a bale of hay
Kleintierstreu=a bag of small animal bedding shavings
Katzenspielzeug=a toy mouse and a ball for a cat
Hundekotbeutel=a roll of dog waste bags
Flohmittel=a pipette of flea treatment with a dog pictogram
Halsband=a dog collar with a tag
Pfannenwender=a spatula
Kochlöffel=wooden spoons
Brotmesser=a serrated bread knife
Käsehobel=a cheese slicer with a slice
Kartoffelstampfer=a potato masher
Salatschüssel=a large salad bowl with servers
Backpinsel=a silicone pastry brush
Auflaufform=a ceramic baking dish with gratin
Muffinförmchen=paper muffin cases
Nudelholz=a wooden rolling pin
Zitruspresse=a lemon juicer with half a lemon
Knoblauchpresse=a garlic press
Pürierstab=an immersion blender
Toaster=a toaster with two toast slices
Wasserkocher=an electric kettle
Kaffeemaschine=a drip coffee maker
Eierbecher=two egg cups with eggs
Teekanne=a teapot
Karaffe=a glass carafe with water
Untersetzer=cork coasters
Tablett=a serving tray
Pfeffermühle=a wooden pepper grinder
Salzstreuer=a salt shaker
Backhandschuhe=a pair of oven mitts
Geschirrtuch=a folded checked dish towel
Fonduegabeln=fondue forks with coloured tips
Raclettegerät=a raclette grill with small pans
Fonduepfanne=a fondue pot caquelon with burner
LED-Streifen=a roll of LED light strip
Kabelbinder=a bundle of cable ties
Mehrfachstecker=a power adapter plug
Smartphone-Halterung=a phone holder stand with a phone
Webcam=a webcam
Festplatte=an external hard drive
Laptoptasche=a laptop bag
Zeitschaltuhr=a plug-in timer socket
Rauchmelder=a smoke detector
Gartenschlauch=a coiled garden hose with a nozzle
Rasendünger=a bag of lawn fertiliser with grass pictogram
Blumenzwiebeln=a few flower bulbs with a tulip
Kräutertopf=a potted basil plant
Unkrautvertilger=a spray bottle with a weed pictogram
Gartenerde=an open bag of potting soil with a handful
Rindenmulch=a pile of bark mulch
Malerkrepp=a roll of masking tape
Farbroller=a paint roller
Schleifpapier=sheets of sandpaper
Silikon=a cartridge of silicone sealant
Gewebeband=a roll of silver duct tape
Maulschlüssel=a spanner wrench
Cutter=a box cutter knife
Wasserwaage=a spirit level
Leiter=a step ladder
Rechen=a garden rake
Schaufel=a garden shovel
Haftnotizen=a block of yellow sticky notes
Textmarker=a yellow highlighter pen
Büroklammern=a pile of paper clips
Hefter=a stapler
Locher=a hole punch
Schulheft=a ruled school exercise book
Zeichenblock=a drawing pad with pencil
Malbuch=a colouring book with crayons
Kalender=a small wall calendar
Geschenkband=a spool of ribbon with a bow
Fotoalbum=a photo album with photos
Würfel=two dice
Gesellschaftsspiel=a board game box with pieces, blank
Rätselheft=a puzzle magazine with a pencil
Kleber=a glue bottle
Mäppchen=a pencil case with pens
""".strip().splitlines())


# Wo der Bilddienst die Reihenfolge nicht eingehalten hat: so liegt es wirklich auf dem Bogen.
ACTUAL = {26: {3: "Reiswaffeln", 4: "Pralinen", 5: "Schoggiriegel", 6: "Lutscher", 7: "Lakritze", 8: "Marshmallows"}}
# Bögen mit weniger als vier Reihen, obwohl vier verlangt waren.
ROWS = {38: 3}
# Nachträglich neu gezeichnet; nach allen anderen, damit die Nummern bleiben.
REDONE_LATE = [["Likör", "Wodka"]]
# Drawn again because without_grid used to paint a white band across light pictures (nests, bowls, cheeses).
# Sheets without grid lines: without_grid would paint over pale pictures.
NO_GRID = {65}
REDONE_SEAM = [["Glasnudeln", "Reisnudeln", "Vollkornreis", "Jasminreis", "Crème fraîche", "Brie", "Quark", "Hüttenkäse", "Camembert",
                "Ziegenkäse", "Blauschimmelkäse"]]


def without_grid(sheet):
    """Feine graue Trennlinien weiss übermalen, die manche Bögen trotz Verbot haben."""
    from PIL import Image, ImageChops, ImageDraw
    red, green, blue = sheet.split()
    darkest = ImageChops.darker(ImageChops.darker(red, green), blue)
    grey = darkest.point(lambda v: 255 if 150 < v < 250 else 0)
    draw = ImageDraw.Draw(sheet)
    width, height = sheet.size
    # Eine Linie ist eine Spalte oder Zeile, die zum grössten Teil hellgrau ist.
    # Only thin lines (at most 6 px wide): a wide grey band is a picture of something pale, not a grid line.
    def thin(flags):
        out, start = [], None
        for i, flag in enumerate(list(flags) + [False]):
            if flag and start is None:
                start = i
            if not flag and start is not None:
                if i - start <= 6:
                    out.extend(range(start, i))
                start = None
        return out
    for x in thin(share > 150 for share in grey.resize((width, 1), Image.BOX).getdata()):
        draw.rectangle((x - 3, 0, x + 3, height), fill="white")
    for y in thin(share > 150 for share in grey.resize((1, height), Image.BOX).getdata()):
        draw.rectangle((0, y - 3, width, y + 3), fill="white")
    return sheet


def slug(name):
    for a, b in (("ä", "ae"), ("ö", "oe"), ("ü", "ue"), ("é", "e"), ("è", "e"), ("î", "i")):
        name = name.lower().replace(a, b)
    return re.sub(r"[^a-z0-9]+", "_", name).strip("_")


def catalog_names():
    block = CATALOG.read_text().split("private val raw = listOf(")[1].split("\n    )\n")[0]
    names = [n for _, line in re.findall(r'"([^"]+)" to "([^"]+)"', block) for n in line.split(",")]
    return list(dict.fromkeys(names))


# Bilder mit abweichendem Dateinamen (wie in Catalog.kt).
OLD = {"Rüebli": "ruebli", "Äpfel": "apfel", "Bananen": "banane", "Tomaten": "tomate", "Käse": "kaese",
       "Härdöpfel": "haerdoepfel", "WC-Papier": "wcpapier"}


# Nachgezeichnet auf eigenen Bögen; ersetzt das Bild vom ersten Durchgang.
REDONE = [["Zucker", "Vanillezucker", "Backpulver", "Batterien", "Weggli"]]


def sheets():
    """Feste Aufteilung: alle beschriebenen Artikel in Katalogreihenfolge, je 16, dann die Nachbesserungen."""
    names = [n for n in catalog_names() if n in DESCRIPTIONS]
    more, third = list(MORE), list(THIRD)
    return [names[i:i + 16] for i in range(0, len(names), 16)] + REDONE + [part[i:i + 16] for part in (more, third) for i in range(0, len(part), 16)] + REDONE_LATE + [list(FOURTH)] + [list(FIFTH)[i:i + 16] for i in range(0, len(FIFTH), 16)] + [list(SIXTH)[i:i + 16] for i in range(0, len(SIXTH), 16)] + REDONE_SEAM


def generate(folder, number):
    target = folder / f"bogen-{number:02}.png"
    if target.exists():
        return f"{number:02} vorhanden"
    names = sheets()[number]
    listing = " ".join(f"{i + 1}) {(DESCRIPTIONS | MORE | THIRD | FOURTH | FIFTH | SIXTH)[n]};" for i, n in enumerate(names))
    spare = 16 - len(names)
    prompt = (
        "The reference image shows only the drawing style, do not include the cheese. Draw an icon sheet in exactly "
        "that flat, matte, softly grained style without outlines. Strict grid of 4 columns and 4 rows on a pure white "
        "background, every icon centered in its own equal cell, all about the same size, filling about 65 percent of "
        "the cell, wide white gaps, nothing touching or crossing into another cell. No grid lines, no numbers, no text, "
        "no letters, no logos, no shadows on the background. "
        + (f"Only the first {len(names)} cells are used, leave the last {spare} cells empty. " if spare else "")
        + "Icons in reading order, left to right, top to bottom: " + listing
    )
    run = subprocess.run(["higgsfield", "generate", "create", "nano_banana_2", "--image", str(REFERENCE),
                          "--aspect_ratio", "1:1", "--prompt", prompt, "--wait", "--json"],
                         capture_output=True, text=True)
    try:
        url = json.loads(run.stdout)[0]["result_url"]
        urllib.request.urlretrieve(url, target)
    except Exception as error:  # kein automatischer zweiter Versuch: jeder kostet
        return f"{number:02} FEHLER {error} {run.stderr[-300:]}"
    return f"{number:02} ok"


def components(mask, width, height):
    seen = bytearray(width * height)
    for start in range(width * height):
        if not mask[start] or seen[start]:
            continue
        seen[start] = 1
        stack, xs, ys = [start], [], []
        while stack:
            p = stack.pop()
            x, y = p % width, p // width
            xs.append(x)
            ys.append(y)
            for q, ok in ((p - 1, x > 0), (p + 1, x < width - 1), (p - width, y > 0), (p + width, y < height - 1)):
                if ok and mask[q] and not seen[q]:
                    seen[q] = 1
                    stack.append(q)
        yield len(xs), min(xs), min(ys), max(xs) + 1, max(ys) + 1, sum(xs) / len(xs), sum(ys) / len(ys)


def cut(folder):
    """Jede zusammenhängende Form gehört zu der Zelle, in der ihr Schwerpunkt liegt."""
    from PIL import Image, ImageDraw, ImageFilter
    ASSETS.mkdir(parents=True, exist_ok=True)
    done = []
    for number, names in enumerate(sheets()):
        source = folder / f"bogen-{number:02}.png"
        if not source.exists():
            continue
        sheet = Image.open(source).convert("RGB")
        if number not in NO_GRID:
            sheet = without_grid(sheet)
        names = [ACTUAL.get(number, {}).get(cell, name) for cell, name in enumerate(names)]
        small = sheet.resize((512, 512))
        mask = small.point(lambda v: 255 if v < 238 else 0).convert("L").point(lambda v: 255 if v else 0)
        mask = mask.filter(ImageFilter.MaxFilter(3))
        boxes = {}
        rows = ROWS.get(number, 4)
        for size, x0, y0, x1, y1, cx, cy in components(mask.tobytes(), 512, 512):
            # Kleinkram weg, und feine Gitterlinien, die manche Bögen trotz Verbot haben.
            if size < 12 or max(x1 - x0, y1 - y0) > 200:
                continue
            cell = min(rows - 1, int(cy * rows // 512)) * 4 + min(3, int(cx // 128))
            b = boxes.get(cell, (x0, y0, x1, y1))
            boxes[cell] = (min(b[0], x0), min(b[1], y0), max(b[2], x1), max(b[3], y1))
        scale = sheet.width / 512
        for cell, name in enumerate(names):
            if cell not in boxes:
                print("leer:", number, name)
                continue
            x0, y0, x1, y1 = (round(v * scale) for v in boxes[cell])
            if max(x1 - x0, y1 - y0) > sheet.width * 0.28:
                print("zu gross, bitte prüfen:", number, name)
            item = sheet.crop((x0, y0, x1, y1))
            side = round(max(item.size) / 0.82)
            tile = Image.new("RGB", (side, side), "white")
            tile.paste(item, ((side - item.width) // 2, (side - item.height) // 2))
            tile.resize((270, 270), Image.LANCZOS).save(ASSETS / f"{slug(name)}.webp", quality=86, method=6)
            if name not in done:
                done.append(name)
    # Prüfblätter mit Namen unter jedem Bild.
    for page in range(0, len(done), 48):
        proof = Image.new("RGB", (8 * 180, 6 * 200), "#d8d8d8")
        draw = ImageDraw.Draw(proof)
        for i, name in enumerate(done[page:page + 48]):
            x, y = (i % 8) * 180, (i // 8) * 200
            proof.paste(Image.open(ASSETS / f"{slug(name)}.webp").resize((176, 176)), (x + 2, y + 2))
            draw.text((x + 6, y + 182), name, fill="black", font_size=15)
        proof.save(folder / f"pruefung-{page // 48}.png")
    print(len(done), "Bilder geschnitten")


# Avatare: ein Bogen 5 x 4 mit Kreisen; Zeilen Männer, Frauen, Buben, Mädchen.
AVATARS = ROOT / "android/app/src/main/assets/avatare"


def avatars(source):
    from PIL import Image
    sheet = Image.open(source).convert("RGB")
    width, height = 600, round(600 * sheet.height / sheet.width)
    mask = sheet.resize((width, height)).point(lambda v: 255 if v < 238 else 0).convert("L").point(lambda v: 255 if v else 0)
    circles = [c for c in components(mask.tobytes(), width, height) if c[3] - c[1] > width / 10]
    circles.sort(key=lambda c: (int(c[6] * 4 // height), c[5]))
    assert len(circles) == 20, f"{len(circles)} Kreise statt 20"
    AVATARS.mkdir(parents=True, exist_ok=True)
    scale = sheet.width / width
    for i, (_, x0, y0, x1, y1, _, _) in enumerate(circles):
        cx, cy, r = (x0 + x1) / 2 * scale, (y0 + y1) / 2 * scale, min(x1 - x0, y1 - y0) / 2 * scale - 3
        face = sheet.crop((round(cx - r), round(cy - r), round(cx + r), round(cy + r)))
        face.resize((256, 256), Image.LANCZOS).save(AVATARS / f"{'mfbg'[i // 5]}{i % 5 + 1}.webp", quality=88, method=6)
    print("20 Avatare geschnitten")


if __name__ == "__main__":
    command = sys.argv[1] if len(sys.argv) > 1 else "plan"
    if command == "plan":
        have = {OLD.get(n, slug(n)) for n in catalog_names()} & {p.stem for p in ASSETS.glob("*")}
        open_names = [n for n in catalog_names() if OLD.get(n, slug(n)) not in have]
        print(len(catalog_names()), "Artikel,", len(open_names), "ohne Bild,", len(sheets()), "Bögen")
        print("ohne Beschreibung:", [n for n in open_names if n not in DESCRIPTIONS | MORE | THIRD | FOURTH | FIFTH | SIXTH])
        print("beschrieben, nicht im Katalog:", [n for n in DESCRIPTIONS | MORE | THIRD | FOURTH | FIFTH if n not in catalog_names()])
    elif command == "erzeugen":
        folder = Path(sys.argv[2])
        folder.mkdir(parents=True, exist_ok=True)
        numbers = [int(a) for a in sys.argv[3:]] or range(len(sheets()))
        with ThreadPoolExecutor(4) as pool:
            for line in pool.map(lambda n: generate(folder, n), numbers):
                print(line, flush=True)
    elif command == "avatare":
        avatars(Path(sys.argv[2]))
    else:
        cut(Path(sys.argv[2]))
