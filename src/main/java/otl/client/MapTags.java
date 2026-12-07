package otl.client;

import java.util.Locale;

/**
 * mcresourcepile's PGM taxonomy (mcresourcepile.github.io/maps/pgm): a map can carry several game
 * tags, exactly as the site's own filter chips do. The table is calibrated against the site's tags
 * for every Warzone/PublicMaps map it already indexes, then extended to the folders it does not.
 */
final class MapTags {
    /** The site's Games chips, in the site's order. */
    static final String[] GAMES={"arcade","bedwars","blitz","bridge","control","core","deathmatch",
        "flag","hill","king","monument","payload","rage","scorebox","timelimit","wool"};

    private static final String[] NONE={};
    private static final String[] ARCADE={"arcade"};
    private static final String[] ARCADE_BLITZ={"arcade","blitz"};
    private static final String[] BLITZ={"blitz"};
    private static final String[] BEDWARS={"bedwars"};
    private static final String[] BRIDGE={"bridge"};
    private static final String[] CONTROL={"control"};
    /** dtc/dtcm destroy a core; the site tags most dtcm maps monument as well. */
    private static final String[] CORE={"core","monument"};
    private static final String[] DEATHMATCH={"deathmatch"};
    private static final String[] FLAG={"flag"};
    private static final String[] FLAG_KING={"flag","king"};
    private static final String[] HILL={"hill","king"};
    private static final String[] KING={"king"};
    private static final String[] MONUMENT={"monument"};
    private static final String[] PAYLOAD={"payload"};
    private static final String[] SCOREBOX={"scorebox"};
    private static final String[] WOOL={"wool"};

    /** Game tags a map path carries, from its top-level folder; empty for mixed/unknown folders. */
    static String[] games(String path){
        return gamesFor(folder(path));
    }

    static String[] gamesFor(String folder){
        if(folder==null)return NONE;
        switch(folder.toLowerCase(Locale.ROOT)){
            case "5cp":return CONTROL;
            case "arcade":return ARCADE;
            case "bedwars":return BEDWARS;
            case "blitz":return BLITZ;
            case "bridge":return BRIDGE;
            case "ctf":return FLAG;
            case "ctw":return WOOL;
            case "dtc":return CORE;
            case "dtcm":return CORE;
            case "dtm":return MONUMENT;
            case "dtw":return MONUMENT;
            case "ffa":return DEATHMATCH;
            case "ffb":return FLAG;
            case "infection":return ARCADE_BLITZ;
            case "kings_conquest":return KING;
            case "kotf":return FLAG_KING;
            case "koth":return HILL;
            case "micro_battles":return ARCADE_BLITZ;
            case "payload":return PAYLOAD;
            case "race":return ARCADE;
            case "scorebox":return SCOREBOX;
            case "survival_games":return BLITZ;
            case "tdm":return DEATHMATCH;
            case "tnt":return ARCADE;
            case "touchdown":return FLAG;
            default:return NONE; // mixed, other, and folders added later stay untagged, like the site
        }
    }

    /** Site team buckets: free for all, exact 2/3/4, 5-7, and 8 or more. */
    static int teamBucket(int teams){
        if(teams<=0)return 0;
        if(teams<=4)return teams;
        return teams<=7?5:8;
    }

    private static String folder(String path){
        String dir=path;
        if(dir.endsWith("/map.png")||dir.endsWith("/map.xml"))dir=dir.substring(0,dir.length()-8);
        for(String prefix:MapRemote.SOURCES)if(dir.startsWith(prefix+"/")){dir=dir.substring(prefix.length()+1);break;}
        int slash=dir.indexOf('/');
        return slash<0?dir:dir.substring(0,slash);
    }
}
