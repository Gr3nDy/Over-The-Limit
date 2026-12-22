package otl.client;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import net.minecraft.util.ResourceLocation;

/** Metadata for one map, read from its map.xml (bundled asset or downloaded copy). */
final class MapInfo {
    final String name, version, objective, created, gamemode, authors, contributors, teams, dir, variants;
    final int players;
    final int maxBuildHeight;
    final boolean bundled;
    final File cache;
    final boolean incomplete;
    final java.util.Set<String> kitBlocks;
    /** Team names in the order declared by the map, without player limits. */
    final List<String> teamOrder;
    /** Named and anonymous regions from the map's <regions> block, as bounding boxes. */
    final java.util.List<Region> regions;
    Region buildable;
    /** Destroyable monument block boxes from the map's <monuments>/<destroyables>; empty on other maps. */
    java.util.List<double[]> monuments=java.util.Collections.emptyList();
    /** Owning team per monument box, aligned with monuments; "" when the XML does not say. */
    java.util.List<String> monumentOwners=java.util.Collections.emptyList();
    /** The materials those blocks are made of, as written in the XML; empty when undeclared. */
    java.util.List<String> monumentMaterials=java.util.Collections.emptyList();
    boolean freeForAll;

    /** One map region, flattened to a bounding box; cylinders/circles/spheres use their extents. */
    static final class Region {
        final String name;
        final double[] min,max;
        Region(String name,double[] box){
            this.name=name==null?"":name;
            this.min=java.util.Arrays.copyOfRange(box,0,3);
            this.max=java.util.Arrays.copyOfRange(box,3,6);
        }
    }

    private MapInfo(String name, String version, String objective, String created, String gamemode,
                     String authors, String contributors, String teams, String dir, int players, boolean bundled, File cache, String variants, boolean incomplete, int maxBuildHeight, java.util.Set<String> kitBlocks, java.util.List<Region> regions, List<String> teamOrder) {
        this.name = name;
        this.version = version;
        this.objective = objective;
        this.created = created;
        this.gamemode = gamemode;
        this.authors = authors;
        this.contributors = contributors;
        this.teams = teams;
        this.dir = dir;
        this.players = players;
        this.bundled = bundled;
        this.cache = cache;
        this.variants=variants;this.incomplete=incomplete;
        this.maxBuildHeight=maxBuildHeight;
        this.kitBlocks=java.util.Collections.unmodifiableSet(new java.util.HashSet<>(kitBlocks));
        this.regions=java.util.Collections.unmodifiableList(regions);
        this.teamOrder=java.util.Collections.unmodifiableList(new ArrayList<>(teamOrder));
    }

    private volatile File pngFile;
    private volatile boolean pngReady;
    ResourceLocation texture() {
        if (bundled) return MapPreview.galleryTexture(dir + "/map.png");
        if (cache == null) return null;
        if (!pngReady) {
            File png = new File(cache, "map.png");
            if (!png.isFile()) return null;
            pngFile = png;
            pngReady = true;
        }
        return MapPreview.fileTexture(dir, pngFile);
    }

    boolean exact(String query){
        if(query.startsWith("CommunityMaps/master/"))query=query.substring("CommunityMaps/master/".length());
        return dir.equals(query)||norm(name).equals(norm(query))||norm(last(dir)).equals(norm(query));
    }

    /** Bundled maps first; the caller falls back to the public repo. */
    static MapInfo findLocal(String query) {
        if(query==null)return null;
        if(query.startsWith("PublicMaps/main/"))query=query.substring("PublicMaps/main/".length());
        else if(query.startsWith("PublicMaps/"))return null;
        if(query.startsWith("CommunityMaps/master/"))query=query.substring("CommunityMaps/master/".length());
        // An exact folder wins over name matching, so a variant opens its own card and preview.
        String bundled=MapPreview.bundledDir(query);
        if(bundled!=null)return read(bundled,true,null);
        String q = norm(query);
        if (q.length() < 2) return null;
        String hit = null;
        for (String p : MapPreviewIndex.PATHS) {
            if (!p.endsWith("/map.xml")) continue;
            String dir = p.substring(0, p.length() - 8);
            if (dir.equals(query) || norm(last(dir)).equals(q)) { hit = dir; break; }
        }
        if (hit == null && MapPreview.namesReady) {
            int best = Integer.MAX_VALUE;
            for (String p : MapPreviewIndex.PATHS) {
                if (!p.endsWith("/map.png")) continue;
                String dir = p.substring(0, p.length() - 8);
                String name = norm(MapPreview.displayName(dir));
                if (name.isEmpty()) continue;
                if ((name.equals(q) || name.startsWith(q) || name.contains(q)) && name.length() < best) {
                    best = name.length();
                    hit = dir;
                }
            }
        }
        if (hit == null) hit = MapPreview.findBundled(query);
        return hit == null ? null : read(hit, true, null);
    }

    static MapInfo read(String dir, boolean bundled, File cache) {
        return read(dir,bundled,cache,MapRemote::cachedInclude);
    }

    static MapInfo read(String dir, boolean bundled, File cache,Function<String,String> includes) {
        String xml=loadXml(dir, bundled, cache);
        // A variant folder ships only its picture; the base map's XML holds its metadata and name.
        String nameOverride=null;
        if(xml==null&&bundled){
            String base=loadXml(parent(dir),true,cache);
            // A variant world, or the base map's own "default" world, has no XML of its own.
            if(base!=null&&(!folderVariant(dir).isEmpty()||declaresWorld(base,last(dir)))){
                xml=base;
                String declared=worldName(base,dir);
                if(!declared.isEmpty())nameOverride=declared;
            }
        }
        return parse(xml, dir, bundled, cache,includes,nameOverride);
    }

    /** map.xml text for a bundled asset or a downloaded copy, or null when there is none. */
    static String loadXml(String dir, boolean bundled, File cache) {
        try (InputStream in = bundled
                ? MapInfo.class.getResourceAsStream("/assets/otl/maps/" + dir + "/map.xml")
                : new FileInputStream(new File(cache, "map.xml"))) {
            if (in == null) return null;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception ignored) { return null; }
    }

    static MapInfo parse(String xml, String dir, boolean bundled, File cache,Function<String,String> includes) {
        return parse(xml,dir,bundled,cache,includes,null);
    }

    private static MapInfo parse(String xml, String dir, boolean bundled, File cache,Function<String,String> includes,String nameOverride) {
        String parent = parent(dir);
        String gamemode = pretty(parent.isEmpty() ? "Other" : last(parent));
        if(xml!=null)try{
            MapXml metadata=new MapXml(xml,includes);
            int players=0;List<String> labels=new ArrayList<>(),teamOrder=new ArrayList<>();
            Element teams=metadata.first("teams");
            if(teams!=null)for(Element team:MapXml.children(teams))if(team.getTagName().equals("team")){
                String max=metadata.expand(team.getAttribute("max"));
                if(max.matches("[0-9]{1,5}"))players+=Integer.parseInt(max);
                String name=metadata.expand(team.getTextContent().trim());
                labels.add(name+(max.isEmpty()?"":" "+max));teamOrder.add(name);
            }
            Element ffa=metadata.first("players");
            if(ffa!=null){String max=metadata.expand(ffa.getAttribute("max"));if(max.matches("[0-9]{1,5}"))players=Integer.parseInt(max);}
            List<String> variants=new ArrayList<>();variants.add("default");
            for(Element e:MapXml.children(metadata.root))if(e.getTagName().equals("variant")&&!e.getAttribute("id").isEmpty())variants.add(e.getAttribute("id"));
            String folderVariant=folderVariant(dir);
            if(!folderVariant.isEmpty()&&!variants.contains(folderVariant))variants.add(folderVariant);
            String objective=metadata.value("objective");
            boolean incomplete=metadata.incomplete&&(objective.isEmpty()||players==0||teams==null||objective.contains("server-defined"));
            String height=metadata.value("maxbuildheight");Element limit=metadata.first("maxbuildheight");
            int maxBuildHeight=height.matches("[0-9]{1,3}")&&limit!=null&&!limit.hasAttribute("place")?Integer.parseInt(height):-1;
            if(maxBuildHeight<1||maxBuildHeight>255)maxBuildHeight=-1;
            java.util.Set<String> kitBlocks=new java.util.HashSet<>();
            NodeList items=metadata.root.getElementsByTagName("item");
            for(int i=0;i<items.getLength();i++){
                Element item=(Element)items.item(i);String material=item.getAttribute("material");
                if(!material.isEmpty())kitBlocks.add(kitMaterial(material));
            }
            List<Region> regions=new ArrayList<>();
            Element regionsEl=metadata.first("regions");
            if(regionsEl!=null)collectRegions(regionsEl,metadata,regions,maxBuildHeight);
            MapInfo result=new MapInfo(nameOverride!=null?nameOverride:nvl(metadata.value("name"),pretty(last(dir))),metadata.value("version"),objective,metadata.value("created"),
                    nvl(metadata.value("gamemode"),gamemode),metadata.people("authors","author"),metadata.people("contributors","contributor"),
                    String.join(", ",labels),dir,players,bundled,cache,String.join(", ",variants),incomplete,maxBuildHeight,kitBlocks,regions,teamOrder);
            result.buildable=buildableRegion(metadata,maxBuildHeight);
            result.monumentOwners=new ArrayList<>();
            result.monuments=monumentBoxes(metadata,regions,maxBuildHeight,result.monumentOwners,result.gamemode);
            result.monumentMaterials=monumentMaterials(metadata);
            result.freeForAll=ffa!=null&&teams==null&&!metadata.incomplete;
            return result;
        }catch(Exception e){System.err.println("OTL: could not read map metadata "+dir+": "+e.getMessage());}
        String variant=folderVariant(dir);
        String declared=variant.isEmpty()?"":variantName(loadXml(parent(dir),bundled,cache),variant);
        String name=declared.isEmpty()?pretty(variant.isEmpty()?dir:parent(dir)):declared;
        return new MapInfo(name,"","","",gamemode,"","","",dir,0,bundled,cache,"default",true,-1,java.util.Collections.emptySet(),java.util.Collections.emptyList(),java.util.Collections.emptyList());
    }

    /** Monument block boxes: listed blocks, shapes and referenced regions; monument-named regions as fallback for Destroy-the-* maps. */
    static java.util.List<double[]> monumentBoxes(MapXml meta,List<Region> regions,int height,List<String> owners,String gamemode){
        java.util.List<double[]> out=new ArrayList<>();
        for(String containerName:new String[]{"monuments","destroyables"}){
            Element container=meta.first(containerName);
            if(container!=null)collectGoals(container,meta,regions,height,out,owners);
        }
        // CTW maps also name regions "monument" for their wool rooms; only Destroy-the-* maps own monuments.
        if(out.isEmpty()&&norm(gamemode).startsWith("dt"))for(Region r:regions)if(norm(r.name).contains("monument"))
            addBox(out,owners,new double[]{r.min[0],r.min[1],r.min[2],r.max[0],r.max[1],r.max[2]},"");
        return out;
    }

    /** Goals nest (<destroyables> inside <destroyables>), and a goal's region may wrap its shape. */
    private static void collectGoals(Element container,MapXml meta,List<Region> regions,int height,List<double[]> out,List<String> owners){
        for(Element goal:MapXml.children(container)){
            String tag=goal.getTagName();
            if(tag.equals("monuments")||tag.equals("destroyables")){collectGoals(goal,meta,regions,height,out,owners);continue;}
            String owner=goal.getAttribute("owner");
            addRegionBox(goal.getAttribute("region"),regions,out,owners,owner);
            for(Element child:MapXml.children(goal))goalChild(child,meta,regions,height,out,owners,owner);
        }
    }

    private static void goalChild(Element child,MapXml meta,List<Region> regions,int height,List<double[]> out,List<String> owners,String owner){
        String tag=child.getTagName();
        if(tag.equals("block")){
            double[] p=p3(meta.expand(child.getTextContent()));
            if(p==null)p=p3(meta.expand(child.getAttribute("location")));
            if(p!=null)addBox(out,owners,new double[]{p[0],p[1],p[2],p[0]+1,p[1]+1,p[2]+1},owner);
        }else if(tag.equals("region")){
            String id=child.getAttribute("id");
            if(id.isEmpty())id=child.getAttribute("region");
            if(id.isEmpty())id=child.getTextContent().trim();
            addRegionBox(meta.expand(id),regions,out,owners,owner);
            for(Element shape:MapXml.children(child))goalChild(shape,meta,regions,height,out,owners,owner);
        }else{
            double[] box=regionBox(child,meta,height);
            if(box!=null)addBox(out,owners,box,owner);
        }
    }

    private static void addRegionBox(String id,List<Region> regions,List<double[]> out,List<String> owners,String owner){
        if(id==null||id.isEmpty())return;
        for(Region r:regions)if(r.name.equals(id))
            addBox(out,owners,new double[]{r.min[0],r.min[1],r.min[2],r.max[0],r.max[1],r.max[2]},owner);
    }

    private static void addBox(List<double[]> out,List<String> owners,double[] box,String owner){
        for(double[] existing:out)if(java.util.Arrays.equals(existing,box))return;
        out.add(box);owners.add(owner==null?"":owner);
    }

    /** Every materials= declaration on monument containers and goals, kept as written. */
    static java.util.List<String> monumentMaterials(MapXml meta){
        java.util.List<String> out=new ArrayList<>();
        for(Element e:meta.elements){
            String tag=e.getTagName();
            if((tag.equals("monuments")||tag.equals("destroyables")||tag.equals("monument")||tag.equals("destroyable"))
                &&e.hasAttribute("materials"))out.add(meta.expand(e.getAttribute("materials")));
        }
        return out;
    }

    /** Only accept a complete, unconditional cuboid allow followed by a global deny. */
    static Region buildableRegion(MapXml meta,int height){
        if(meta.incomplete||!meta.included.isEmpty()||meta.first("variant")!=null||meta.first("filters")!=null||height>0
            ||meta.root.getElementsByTagName("if").getLength()>0||meta.root.getElementsByTagName("unless").getLength()>0)return null;
        Element container=meta.first("regions");
        if(container==null)return null;
        List<Element> rules=new ArrayList<>(),shapes=new ArrayList<>();
        for(Element element:MapXml.children(container)){
            if(element.getTagName().equals("apply")&&(element.hasAttribute("block")||element.hasAttribute("block-place")))rules.add(element);
            else if(element.hasAttribute("id"))shapes.add(element);
        }
        if(rules.size()!=2)return null;
        Element allow=rules.get(0),deny=rules.get(1);
        if(!"always".equals(allow.getAttribute("block"))||!"never".equals(deny.getAttribute("block"))
            ||!"everywhere".equals(deny.getAttribute("region"))||allow.hasAttribute("block-place")||deny.hasAttribute("block-place"))return null;
        String id=allow.getAttribute("region");
        if(id.isEmpty())return null;
        for(Element shape:shapes)if(id.equals(shape.getAttribute("id"))&&shape.getTagName().equals("cuboid")){
            double[] box=regionBox(shape,meta,height);
            if(box!=null&&!meta.incomplete)return new Region("Buildable area",box);
        }
        return null;
    }

    /** Flattens shape children (through union/intersection) into bounding boxes; everything else is skipped. */
    private static void collectRegions(Element container,MapXml meta,List<Region> out,int height){
        for(Element e:MapXml.children(container)){
            String tag=e.getTagName();
            if(tag.equals("union")||tag.equals("intersection"))collectRegions(e,meta,out,height);
            else{
                double[] box=regionBox(e,meta,height);
                if(box!=null&&out.size()<2000)out.add(new Region(meta.expand(e.getAttribute("id")),box));
            }
        }
    }

    /** Bounding box of one shape in world coordinates; null for unrecognized or non-numeric regions. */
    private static double[] regionBox(Element e,MapXml meta,int height){
        // 2D shapes (rectangle/circle) have no y level: span the map's build limit instead of the full world.
        double top=height>0?height+1:256;
        String tag=e.getTagName();
        try{
            switch(tag){
                case "cuboid":{
                    double[] a=p3(meta.expand(e.getAttribute("min"))),b=p3(meta.expand(e.getAttribute("max")));
                    if(a!=null&&b==null){ // size form: exclusive max is min plus the size
                        double[] s=p3(meta.expand(e.getAttribute("size")));
                        if(s!=null)return new double[]{a[0],a[1],a[2],a[0]+s[0],a[1]+s[1],a[2]+s[2]};
                    }
                    if(a==null||b==null)return null;
                    return new double[]{Math.min(a[0],b[0]),Math.min(a[1],b[1]),Math.min(a[2],b[2]),Math.max(a[0],b[0])+1,Math.max(a[1],b[1])+1,Math.max(a[2],b[2])+1};
                }
                case "rectangle":{
                    double[] a=p2(meta.expand(e.getAttribute("min"))),b=p2(meta.expand(e.getAttribute("max")));
                    if(a!=null&&b==null){
                        double[] s=p2(meta.expand(e.getAttribute("size")));
                        if(s!=null)return new double[]{a[0],0,a[1],a[0]+s[0],top,a[1]+s[1]};
                    }
                    if(a==null||b==null)return null;
                    return new double[]{Math.min(a[0],b[0]),0,Math.min(a[1],b[1]),Math.max(a[0],b[0])+1,top,Math.max(a[1],b[1])+1};
                }
                case "cylinder":{
                    double[] base=p3(meta.expand(e.getAttribute("base")));
                    if(base==null)return null;
                    double r=Double.parseDouble(meta.expand(e.getAttribute("radius")));
                    double h=Math.max(1,Double.parseDouble(meta.expand(e.getAttribute("height"))));
                    return new double[]{base[0]-r,base[1],base[2]-r,base[0]+r,base[1]+h,base[2]+r};
                }
                case "circle":{
                    double[] c=p2(meta.expand(e.getAttribute("center")));
                    if(c==null)return null;
                    double r=Double.parseDouble(meta.expand(e.getAttribute("radius")));
                    return new double[]{c[0]-r,0,c[1]-r,c[0]+r,top,c[1]+r};
                }
                case "sphere":{
                    double[] o=p3(meta.expand(e.getAttribute("origin")));
                    if(o==null)return null;
                    double r=Double.parseDouble(meta.expand(e.getAttribute("radius")));
                    return new double[]{o[0]-r,o[1]-r,o[2]-r,o[0]+r,o[1]+r,o[2]+r};
                }
                case "block":{
                    double[] b=p3(e.getTextContent().trim());
                    return b==null?null:new double[]{b[0],b[1],b[2],b[0]+1,b[1]+1,b[2]+1};
                }
                case "point":{
                    double[] b=p3(e.getTextContent().trim());
                    return b==null?null:new double[]{b[0]-.5,b[1]-.5,b[2]-.5,b[0]+.5,b[1]+.5,b[2]+.5};
                }
            }
        }catch(NumberFormatException ignored){}
        return null;
    }

    private static double[] p3(String v){
        if(v==null)return null;
        String[] parts=v.trim().split(",");
        try{
            if(parts.length!=3)return null;
            return new double[]{Double.parseDouble(parts[0].trim()),Double.parseDouble(parts[1].trim()),Double.parseDouble(parts[2].trim())};
        }catch(NumberFormatException e){return null;}
    }

    private static double[] p2(String v){
        if(v==null)return null;
        String[] parts=v.trim().split(",");
        try{
            if(parts.length!=2)return null;
            return new double[]{Double.parseDouble(parts[0].trim()),Double.parseDouble(parts[1].trim())};
        }catch(NumberFormatException e){return null;}
    }

    /** Folder names that mark a variant world of the map folder above them. */
    static final String[] VARIANTS={"christmas","halloween","pride","april_fools","easter","summer","winter","new_year","valentines","birthday","anniversary","spooky","festive"};

    private static final Pattern VARIANT_TAG=Pattern.compile("<variant\\b([^>]*?)(?:/>|>(.*?)</variant>)",Pattern.DOTALL);
    private static final Pattern NAME_TAG=Pattern.compile("<name>(.*?)</name>",Pattern.DOTALL);

    /** The variant a directory is nested under, or "" for a normal map. */
    static String folderVariant(String dir){
        // <gamemode>/christmas is a map called Christmas; a variant needs a map folder above it.
        if(dir.split("/").length<3)return "";
        String last=last(dir).toLowerCase(Locale.ROOT);
        for(String variant:VARIANTS)if(variant.equals(last))return variant;
        return "";
    }

    /** The name a variant world declares in the base map.xml, e.g. "Christmas Country"; "" when it declares none. */
    static String variantName(String baseXml,String variant){
        if(baseXml==null||variant==null||variant.isEmpty())return "";
        Matcher tag=VARIANT_TAG.matcher(baseXml);
        while(tag.find()){
            if(!tag.group(1).matches("(?s).*\\bid=\""+Pattern.quote(variant)+"\"(?s).*"))continue;
            String label=tag.group(2)==null?"":tag.group(2).replaceAll("<[^>]*>","").trim();
            if(label.isEmpty())return "";
            // An overriding variant replaces the map name outright; otherwise it is read as "<map> <variant>".
            if(tag.group(1).matches("(?s).*\\boverride=\"true\".*"))return label;
            Matcher name=NAME_TAG.matcher(baseXml);
            return name.find()?name.group(1).trim()+" "+label:label;
        }
        return "";
    }

    /** The name a folder with no XML of its own inherits from its base map; "" when it is not one of its worlds. */
    static String worldName(String baseXml,String dir){
        if(baseXml==null||!declaresWorld(baseXml,last(dir)))return "";
        // A world folder is named by its variant id, whether or not that id is a seasonal folder name.
        String declared=variantName(baseXml,last(dir));
        return declared.isEmpty()?mapName(baseXml):declared;
    }

    /** True when the XML declares this folder as a variant's id or world, self-closing tags included. */
    static boolean declaresWorld(String xml,String folder){
        if(xml==null||folder==null||folder.isEmpty())return false;
        return xml.matches("(?s).*<variant\\b[^>]*\\b(?:id|world)=\""+Pattern.quote(folder)+"\"[^>]*>.*");
    }

    private static String mapName(String xml){
        Matcher name=NAME_TAG.matcher(xml);
        return name.find()?name.group(1).trim():"";
    }

    private static String nvl(String value, String fallback) {
        return value == null || value.isEmpty() ? fallback : value;
    }

    static String parent(String dir) {
        int slash = dir.lastIndexOf('/');
        return slash < 0 ? "" : dir.substring(0, slash);
    }

    private static String last(String path) {
        int slash = path.lastIndexOf('/');
        return slash < 0 ? path : path.substring(slash + 1);
    }

    private static String pretty(String segment) {
        String s = segment.replace('_', ' ').trim();
        if (s.length() <= 4) return s.toUpperCase(Locale.ROOT);
        StringBuilder out = new StringBuilder();
        for (String word : s.split(" ")) {
            if (word.isEmpty()) continue;
            if (out.length() > 0) out.append(' ');
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }

    /** Lowercase letters and digits only, so "100 Rooms" == "100_rooms". */
    static String norm(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder();
        for (char c : s.toLowerCase(Locale.ROOT).toCharArray()) if (Character.isLetterOrDigit(c)) out.append(c);
        return out.toString();
    }

    static String kitMaterial(String value){
        String s=value.toLowerCase(Locale.ROOT).trim();
        int colon=s.indexOf(':');if(colon>=0)s=s.substring(0,colon);
        return norm(s.replace(' ','_').replace('-', '_'));
    }
}
