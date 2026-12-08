package com.dungeonbound.game.story;

import com.badlogic.gdx.graphics.Color;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Data ng bawat creature sa wiki. Dagdag lang ng bagong linya sa ALL para sa bagong card. */
public final class WikiCreature {

    /** Laki ng isang frame sa spritesheet (assets/wiki-src/anim_<id>.png), nakahilera na square frames. */
    public static final int FRAME_SIZE = 256;

    public final String id;        // gamitin ito sa WikiProgress.unlock("tiyanak")
    public final int number;       // 1 -> "001" (nakabakat na rin sa card art)
    public final String name;
    public final String cardRegion;// region name sa wiki.atlas ("card_<id>")
    public final String animRegion;// region name sa wiki.atlas ("anim_<id>")
    public final String blurRegion;// region name sa wiki.atlas ("blur_<id>")
    public final String cardFile;  // legacy path
    public final String animFile;  // legacy path
    public final String blurFile;  // legacy path
    public final String loreTl;    // Tagalog lore
    public final String loreEn;    // English lore
    public final Color bg;         // kulay ng buong background
    public final Color panel;      // kulay ng lore panel
    public final Color bar;        // kulay ng title bar

    private WikiCreature(String id, int number, String name, String loreTl, String loreEn,
                         Color bg, Color panel, Color bar) {
        this(id, number, name, loreTl, loreEn, bg, panel, bar, id);
    }

    /**
     * @param animId atlas anim stem, only when the source anim spritesheet was packed
     *               under the other creature's name. Cards and blurred cards always
     *               use this creature's own id.
     */
    private WikiCreature(String id, int number, String name, String loreTl, String loreEn,
                         Color bg, Color panel, Color bar, String animId) {
        this.id = id; this.number = number; this.name = name;
        this.cardRegion = "card_" + id;
        this.animRegion = "anim_" + animId;
        this.blurRegion = "blur_" + id;
        this.cardFile = "wiki/card_" + id + ".png";
        this.animFile = "wiki/anim_" + animId + ".png";
        this.blurFile = "wiki/blur_" + id + ".png";
        this.loreTl = loreTl;
        this.loreEn = loreEn;
        this.bg = bg; this.panel = panel; this.bar = bar;
    }

    public String getLore() {
        return Lang.isTL() ? loreTl : loreEn;
    }

    private static Color rgb(int r, int g, int b) { return new Color(r / 255f, g / 255f, b / 255f, 1f); }

    /**
     * Bestiary order follows the number printed on each card: 001 Tiyanak, 002 Berberoka,
     * 003 Balbal, 004 Amalanhig, 005 Aswang, 006 Manananggal, 007 Kapre, 008 Tikbalang.
     * The printed badges are baked into the card art, so these numbers must match the art.
     */
    public static final List<WikiCreature> ALL = Collections.unmodifiableList(Arrays.asList(

        new WikiCreature("tiyanak", 1, "Tiyanak",
            "Ang Tiyanak ay isang nilalang sa mitolohiyang Pilipino na nagpapanggap bilang umiiyak na "
          + "sanggol upang akitin ang mga tao. Karaniwan itong lumilitaw sa gilid ng daan, gubat, bukid, "
          + "o latian; kapag nilapitan o hinawakan, nagpapakita ito ng tunay nitong anyo at inaatake ang biktima."
          + "\n\n"
          + "Madalas inilalarawan ang Tiyanak bilang mapanlinlang at mapanganib, hindi basta-bastang bata. "
          + "Ginagamit nito ang hitsura at iyak ng isang inosenteng sanggol para makuha ang tiwala ng biktima; "
          + "kapag nasa malapit na ito, saka nito ipinapakita ang tunay na anyo."
          + "\n\n"
          + "May mga kuwento ring ang Tiyanak ay kumukuha o dinadala ang mga bata o matatandang tao, at minsan "
          + "ay nagpapakita bilang grupo sa mga bundok o gubat."
          + "\n\n"
          + "Ang Tiyanak ay itinuturing na isa sa mga kilalang nilalang sa Philippine folklore. Sa maraming "
          + "kuwento, ito ay laging mapanganib at gumagamit ng anyo ng sanggol upang makuha ang kumpiyansa ng mga tao.",

            "The Tiyanak is a creature from Philippine mythology that mimics the cries of a baby to lure "
          + "unsuspecting travelers. It commonly appears along roadsides, deep forests, open fields, "
          + "or swamps; once approached or touched, it reveals its true, monstrous form and attacks its victim."
          + "\n\n"
          + "The Tiyanak is often depicted as cunning and lethal, far from a harmless child. "
          + "It uses the guise and wails of an innocent infant to gain the victim's trust; "
          + "only when they draw close does it unveil its sharp claws, fangs, and predatory nature."
          + "\n\n"
          + "Folktales also tell of Tiyanaks abducting children or elderly wanderers, leading them "
          + "astray into desolate wilderness, occasionally appearing in packs across mountains and dense forests."
          + "\n\n"
          + "Regarded as one of the most iconic creatures in Philippine folklore, the Tiyanak remains an enduring "
          + "symbol of deceit in the wild, preying upon human compassion and the instinct to protect the helpless.",
            rgb(49, 18, 25), rgb(66, 23, 23), rgb(129, 27, 27)),

        new WikiCreature("berberoka", 2, "Berberoka",
            "Ang Berberoka ay isang nilalang sa mitolohiyang Pilipino na naninirahan sa mga ilog, lawa, "
          + "swamp, o latian. Karaniwan itong lumilitaw sa mga lugar na may tubig; kapag nalapitan o nakita, "
          + "maaari nitong litawin, ligawin, o saktan ang tao."
          + "\n\n"
          + "Madalas inilalarawan ang Berberoka bilang mapanlinlang at mapanganib, hindi basta-bastang "
          + "nilalang. Ginagamit nito ang pag-ubos ng tubig sa ilog o lawa upang makita ang mga isda; kapag "
          + "pumasok ang tao para kumuha ng isda, ibinubuhos nito ang tubig upang malunod ang biktima."
          + "\n\n"
          + "May mga kuwento ring ang Berberoka ay kumakain ng tao, nagpapalit ng sukat, at maaaring "
          + "magpakita bilang malaking nilalang sa tubig."
          + "\n\n"
          + "Ang Berberoka ay itinuturing na isa sa mga kilalang nilalang sa Philippine folklore. Sa maraming "
          + "kuwento, ito ay laging mapanganib at gumagamit ng tubig upang makuha ang kumpiyansa ng mga tao.",

            "The Berberoka is a creature from Philippine mythology said to dwell in rivers, lakes, swamps, "
          + "and marshy lowlands. It usually appears near water; when approached or seen, it can confuse, "
          + "mislead, or harm a person."
          + "\n\n"
          + "It is often described as cunning and dangerous rather than a simple beast. The Berberoka drains "
          + "water from a river or lake to expose the fish, and when a person wades in to gather them, it "
          + "releases the water in a rush to drown its victim."
          + "\n\n"
          + "Other tales say the Berberoka devours people, changes its size, and may appear as a huge "
          + "creature in the water."
          + "\n\n"
          + "The Berberoka is counted among the well-known creatures of Philippine folklore. In many stories "
          + "it is always dangerous, using water to win the trust of people.",
            rgb(5, 60, 20), rgb(59, 133, 58), rgb(34, 75, 43),
            "balbal"), // anim sheet is packed as anim_balbal; the card/blur use berberoka art

        new WikiCreature("balbal", 3, "Balbal",
            "Ang Balbal ay isang nilalang sa mitolohiyang Pilipino na kumakain ng bangkay o laman ng mga "
          + "patay. Karaniwan itong lumilitaw sa mga libingan, gubat, o liblib na lugar; kapag may bangkay, "
          + "sinasabing kinukuha nito ito upang kainin."
          + "\n\n"
          + "Madalas inilalarawan ang Balbal bilang mapanlinlang at mapanganib, hindi basta-bastang tao. "
          + "Ginagamit nito ang matalim na kuko at ngipin upang punitin ang laman at buto ng bangkay; sa ilang "
          + "kuwento, nagpapalit ito ng anyo upang makalapit sa mga tao."
          + "\n\n"
          + "May mga kuwento ring ang Balbal ay kumukuha ng bangkay bago pa ito mailibing, at minsan ay "
          + "nagpapakita bilang ibon, aso, itim na pusa, o malaking baboy."
          + "\n\n"
          + "Ang Balbal ay itinuturing na isa sa mga kilalang nilalang na kaugnay ng aswang. Sa maraming "
          + "kuwento, ito ay laging mapanganib at kumakain ng laman ng mga patay.",

            "The Balbal is a creature from Philippine mythology that feeds on corpses or the flesh of the "
          + "dead. It usually appears in graveyards, forests, or remote places; when a body is present, it is "
          + "said to take it away to eat."
          + "\n\n"
          + "The Balbal is often described as cunning and dangerous, not an ordinary person. It uses sharp "
          + "claws and teeth to tear the flesh and bone of a corpse; in some tales it changes shape to "
          + "approach the living."
          + "\n\n"
          + "Stories also say the Balbal steals bodies before burial, and sometimes appears as a bird, a dog, "
          + "a black cat, or a large pig."
          + "\n\n"
          + "The Balbal is considered one of the well-known creatures associated with the aswang. In many "
          + "stories it is always dangerous and feeds on the flesh of the dead.",
            rgb(4, 35, 64), rgb(29, 65, 115), rgb(15, 37, 74),
            "berberoka"), // anim sheet is packed as anim_berberoka; the card/blur use balbal art

        new WikiCreature("amalanhig", 4, "Amalanhig",
            "Ang Amalanhig (o Maranhig) ay isang nilalang sa mitolohiyang Pilipino na nauugnay sa mga patay "
          + "na bumabangon mula sa libingan. Karaniwan itong lumilitaw sa mga libingan, gubat, o malalayong "
          + "lugar; kapag nakita, maaari nitong litawin, ligawin, o saktan ang tao."
          + "\n\n"
          + "Madalas inilalarawan ang Amalanhig bilang mapanlinlang at mapanganib, hindi basta-bastang tao. "
          + "Ginagamit nito ang anyo ng patay na tao upang makalapit sa mga biktima; kapag nasa malapit na "
          + "ito, saka nito ipinapakita ang tunay nitong anyo."
          + "\n\n"
          + "May mga kuwento ring ang Amalanhig ay kumukuha o dinadala ang mga bata o matatandang tao, at "
          + "minsan ay nagpapakita bilang grupo sa mga gubat o bundok."
          + "\n\n"
          + "Ang Amalanhig ay itinuturing na isa sa mga kilalang nilalang sa Western Visayan folklore. Sa "
          + "maraming kuwento, ito ay laging mapanganib at gumagamit ng anyo ng patay upang makuha ang "
          + "kumpiyansa ng mga tao.",

            "The Amalanhig (or Maranhig) is a creature from Philippine mythology associated with the dead "
          + "rising from their graves. It usually appears in graveyards, forests, or remote places; when seen, "
          + "it can confuse, mislead, or harm a person."
          + "\n\n"
          + "The Amalanhig is often described as cunning and dangerous, not an ordinary person. It uses the "
          + "form of a dead person to approach its victims; when it is close, it reveals its true nature."
          + "\n\n"
          + "Stories also say the Amalanhig takes or carries away children or elderly people, and sometimes "
          + "appears in groups in forests or mountains."
          + "\n\n"
          + "The Amalanhig is regarded as one of the well-known creatures of Western Visayan folklore. In many "
          + "stories it is always dangerous, using the form of the dead to win people's trust.",
            rgb(91, 76, 17), rgb(133, 91, 19), rgb(74, 51, 20)),

        new WikiCreature("aswang", 5, "Aswang",
            "Ang Aswang ay isang nilalang sa mitolohiyang Pilipino na nagpapanggap bilang ordinaryong tao sa "
          + "araw. Karaniwan itong lumilitaw sa mga barangay, gubat, bukid, o malalayong lugar; kapag dumating "
          + "ang gabi, nagpapakita ito ng tunay nitong anyo at inaatake ang mga tao."
          + "\n\n"
          + "Madalas inilalarawan ang Aswang bilang mapanlinlang at mapanganib, hindi basta-bastang tao. "
          + "Ginagamit nito ang hitsura ng ordinaryong tao upang makalapit sa mga tao; kapag nasa malapit na "
          + "ito, saka nito ipinapakita ang tunay nitong anyo."
          + "\n\n"
          + "May mga kuwento ring ang Aswang ay kumakain ng bangkay, sumisipsip ng dugo, o kumakain ng laman "
          + "ng mga tao. Sa ilang lugar, ito ay nagpapakita bilang hayop, ibon, o iba pang anyo."
          + "\n\n"
          + "Ang Aswang ay hindi isang iisang nilalang lamang. Sa maraming kuwento, ito ay pangkalahatang "
          + "tawag para sa iba't ibang mapanganib na nilalang na kumakain ng laman, sumisipsip ng dugo, o "
          + "gumagamit ng masamang salamangka.",

            "The Aswang is a shape-shifting entity from Philippine folklore that masquerades as an ordinary person "
          + "by daylight. Living quietly among villages, rural outskirts, or woodland fringes, it drops its mortal "
          + "facade when darkness falls to stalk human prey."
          + "\n\n"
          + "Renowned for its cunning deception, the Aswang is deadly and elusive. It blends seamlessly with everyday "
          + "townsfolk to observe habits and discover vulnerabilities before striking when its targets are isolated."
          + "\n\n"
          + "Folklore recounts diverse variations: some feed on flesh, others drink blood or steal corpses, "
          + "transforming into black dogs, wild boars, or nocturnal birds to prowl unnoticed beneath the moon."
          + "\n\n"
          + "Rather than a single species, 'Aswang' serves as an umbrella term for a variety of predatory ghouls, "
          + "vampires, and dark sorcerers, representing the deep dread of supernatural terror in Philippine mythology.",
            rgb(18, 34, 49), rgb(33, 50, 67), rgb(22, 37, 60)),

        new WikiCreature("manananggal", 6, "Manananggal",
            "Ang Manananggal ay isang nilalang sa mitolohiyang Pilipino na nagpapanggap bilang ordinaryong tao "
          + "sa araw, karaniwang babae. Karaniwan itong lumilitaw sa mga liblib na lugar, gubat, o malalayong "
          + "bahay; kapag dumating ang gabi, naghihiwalay ang itaas nitong katawan mula sa ibabang bahagi at "
          + "lumilipad ito upang manginain."
          + "\n\n"
          + "Madalas inilalarawan ang Manananggal bilang mapanlinlang at mapanganib, hindi basta-bastang tao. "
          + "Ginagamit nito ang itsura ng ordinaryong babae upang makalapit sa mga tao; kapag gabi na, saka "
          + "nito ipinapakita ang tunay nitong anyo."
          + "\n\n"
          + "May mga kuwento ring ang Manananggal ay sumisipsip ng dugo, inaatake ang mga buntis o sanggol, at "
          + "maaaring patayin kung matatagpuan ang ibabang bahagi ng katawan nito bago ito makabalik."
          + "\n\n"
          + "Ang Manananggal ay itinuturing na isa sa mga kilalang nilalang na kaugnay ng aswang. Sa maraming "
          + "kuwento, ito ay laging mapanganib at kumakain o sumisipsip ng dugo ng mga tao.",

            "The Manananggal is a terrifying creature from Philippine folklore appearing by day as an unassuming woman. "
          + "Under the cover of night, its upper torso severs entirely from its lower body, taking flight with bat-like "
          + "wings in search of victims."
          + "\n\n"
          + "Deceptively harmless during waking hours, it stalks secluded barrios and rural rooftops after sunset, "
          + "perching above thatched roofs while extending an elongated, tubular tongue to siphon the life of its sleeping prey."
          + "\n\n"
          + "Infamous for targeting pregnant mothers and infants, its greatest vulnerability lies in its grounded lower half; "
          + "scattering salt, ash, or crushed garlic over the severed torso prevents reconnection, destroying it at sunrise."
          + "\n\n"
          + "One of the most widely feared monsters in Philippine demonology, the Manananggal stands as a haunting "
          + "testament to nocturnal danger and fractured duality in local myth.",
            rgb(21, 18, 49), rgb(43, 33, 67), rgb(24, 20, 48)),

        new WikiCreature("kapre", 7, "Kapre",
            "Ang Kapre ay isang nilalang sa mitolohiyang Pilipino na naninirahan sa malalaking matatandang puno, "
          + "lalo na sa balete, akasya, at mangga. Karaniwan itong lumilitaw sa gubat, bukid, liblib na daan, o "
          + "malapit sa mga puno; kapag nalapitan o nagalit, maaari nitong litawin, ligawin, o saktan ang tao."
          + "\n\n"
          + "Madalas inilalarawan ang Kapre bilang higanteng, itim, at mabalahibong nilalang na nakaupo sa sanga "
          + "habang nanunog ng malaking tabako o sigarilyo. Ginagamit nito ang amoy ng usok, liwanag ng sigarilyo "
          + "sa dilim, tawa, at ingay mula sa itaas upang takutin ang mga dumadaan."
          + "\n\n"
          + "May mga kuwento ring ang Kapre ay nagpapalit ng sukat at nagpapakita bilang ordinaryong tao upang "
          + "makalapit sa mga tao. Sa ilang salaysay, naaakit ito sa magagandang babae at minsan ay nagpapakita "
          + "bilang grupo sa mga gubat o bundok."
          + "\n\n"
          + "Ang Kapre ay hindi laging masamang nilalang. Sa maraming kuwento, ito ay tagapagbantay ng puno at "
          + "nagpaparusa lamang sa mga taong nag-iingay, nanghihiwa ng sanga, o sumusunog ng kagubatan.",

            "The Kapre is a legendary giant from Philippine mythology that dwells in large, ancient trees, "
          + "especially balete, acacia, and mango trees. It lurks within forests, farmlands, lonely paths, "
          + "or near sacred groves; if provoked or encroached upon, it can disorient, lead travelers astray, or inflict harm."
          + "\n\n"
          + "Often depicted as a towering, dark, and hairy giant sitting atop thick branches while smoking an "
          + "endless cigar. It uses the pungent smell of burning tobacco, glowing embers in the canopy, "
          + "deep laughter, and rustling boughs to startle passersby in the dead of night."
          + "\n\n"
          + "Stories tell that Kapres can shift their size to blend among humans or pursue their desires. "
          + "In several regional legends, they are known to become infatuated with beautiful mortal women, "
          + "guarding their homes from the shadows."
          + "\n\n"
          + "A Kapre is not entirely malevolent by nature. In many tales, it acts as a sentinel of ancient trees, "
          + "punishing only those who disrespect nature by making reckless noise, cutting branches, or burning sacred groves.",
            rgb(15, 15, 15), rgb(31, 29, 28), rgb(25, 16, 16)),

        new WikiCreature("tikbalang", 8, "Tikbalang",
            "Ang Tikbalang ay isang nilalang sa mitolohiyang Pilipino na naninirahan sa mga bundok, gubat, at "
          + "malalayong daan. Karaniwan itong lumilitaw sa mga lugar kung saan madaling maligaw ang mga tao; "
          + "kapag nalapitan o nakita, maaari nitong litawin, ligawin, o patawanin ang tao."
          + "\n\n"
          + "Madalas inilalarawan ang Tikbalang bilang matangkad, mahabang binti, may paa ng kabayo, at ulo ng "
          + "kabayo. Ginagamit nito ang paglilitaw, pag-imbento ng mga tunog, at pagliligaw ng daan upang "
          + "maligaw o matakot ang mga dumadaan."
          + "\n\n"
          + "May mga kuwento ring ang Tikbalang ay nagpapakita bilang buong kabayo, nagpapalit ng anyo, at "
          + "maaaring makuha ang isang espesyal na buhok nito upang masakop o maging kaibigan."
          + "\n\n"
          + "Ang Tikbalang ay hindi laging masamang nilalang. Sa maraming kuwento, ito ay mapanlinlang o "
          + "mapang-asar, ngunit maaari ring maging tagapagbantay ng gubat o bundok kung igagalang ng mga tao.",

            "The Tikbalang is a mythical trickster dwelling in remote mountains, forests, and desolate crossroads. "
          + "It lurks where travelers easily lose their bearings, using illusions and shifting landmarks to trap "
          + "wanderers in endless circles."
          + "\n\n"
          + "Typically described as an extraordinarily tall creature with disproportionately long limbs, hooves, "
          + "and the head of an equine stallion. It disorients travelers through phantom noises, mimicking familiar "
          + "voices and rearranging paths in the woods."
          + "\n\n"
          + "Tradition says one can tame a wild Tikbalang by leaping onto its back during a frenzy and plucking a "
          + "golden spine from its mane, transforming the mischievous beast into a loyal servant."
          + "\n\n"
          + "The Tikbalang is rarely outright evil, but rather an unpredictable trickster and guardian of mountain "
          + "wilderness, turning its wrath only against those who dishonor the sanctity of the wilderness.",
            rgb(20, 49, 18), rgb(35, 67, 33), rgb(25, 48, 19))
    ));
}
