package otl.client;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.event.ClickEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import org.lwjgl.input.Keyboard;

/**
 * Bundled CommunityMaps previews for map voting books.
 *
 * The book screen is obfuscated on Lunar/Ichor, so the hovered page lines are found by
 * scanning the screen fields by type instead of by name (names are remapped at runtime).
 */
final class MapPreview {
    private static final Pattern NAME_TAG=Pattern.compile("<name>(.*?)</name>",Pattern.DOTALL);
    private static final Pattern VARIANT_TAG=Pattern.compile("<variant\\b[^>]*>(.*?)</variant>",Pattern.DOTALL);
    private static final Pattern XML_RESPONSE=Pattern.compile("^XML:\\s*OvercastCommunity/(PublicMaps|CommunityMaps)\\s+/?([^\\s]+).*$");
    private static final Pattern PLAYING_RESPONSE=Pattern.compile("^Playing (.+) by .+$");
    private static final Pattern VOTE_TAGS=Pattern.compile("(?im)^\\s*Tags?\\s*:\\s*([^\\r\\n]+)");
    private static final Pattern RESPONSE_TITLE=Pattern.compile("^\\s{4,}.+\\s{4,}$");
    private static final Pattern VERSION_SUFFIX=Pattern.compile("\\s+\\d+\\.\\d+(?:\\.\\d+)*$");
    private static final int TEXTURE_CACHE_LIMIT=256;
    /** Bounded LRU for preview textures so a long-lived client cannot grow without eviction. */
    private static final class TextureCache extends java.util.LinkedHashMap<String,ResourceLocation>{
        TextureCache(){super(256,0.75F,true);}
        @Override protected boolean removeEldestEntry(java.util.Map.Entry<String,ResourceLocation> eldest){
            if(size()<=TEXTURE_CACHE_LIMIT)return false;
            MinecraftAccess.get().getTextureManager().deleteTexture(eldest.getValue());
            return true;
        }
    }
    private static final Map<String,ResourceLocation> textures=new TextureCache();
    private static final Map<String,Entry> entries=new ConcurrentHashMap<>();
    private static final Map<String,String> nameCache=new ConcurrentHashMap<>();
    private final Set<String> namePending=ConcurrentHashMap.newKeySet();
    private final Set<String> modePending=ConcurrentHashMap.newKeySet();
    static volatile boolean namesReady;
    /** Bumped whenever a name that was not known at sort time arrives, so the gallery can re-sort. */
    static volatile int nameVersion;
    private final ExecutorService worker=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"OTL Map Names");t.setDaemon(true);return t;});
    private final List<Entry> all=new ArrayList<>();
    private List<String> hoverCatalog;
    private final List<Entry> remoteEntries=new ArrayList<>();
    private final Map<String,String> modes=new ConcurrentHashMap<>();
    private final Map<String,String> chatMaps=new ConcurrentHashMap<>();
    static final MapPreview INSTANCE=new MapPreview();
    private String pendingQuery, responseTitle;
    private long waitingUntil;
    private static volatile long lastResponseAt,mapCommandAt;
    private Object pendingConnection;
    private GuiScreen commandScreen, inputScreen;

    static final CommandBase COMMAND=new CommandBase(){
        public String getCommandName(){return "map";}
        public String getCommandUsage(ICommandSender sender){return "/map [name]";}
        public int getRequiredPermissionLevel(){return 0;}
        public void processCommand(ICommandSender sender,String[] args){
            if(!Otl.requireEnabled(sender))return;
            String command="/map"+(args.length==0?"":" "+String.join(" ",args));
            noteMapCommand();
            if(!INSTANCE.queueCommand(command))MinecraftAccess.get().thePlayer.sendChatMessage(command);
        }
    };

    private MapPreview(){
        for(String path:MapPreviewIndex.PATHS)if(path.endsWith("/map.png")){
            String dir=path.substring(0,path.length()-8);
            String folder=dir.substring(dir.lastIndexOf('/')+1);
            Entry e=new Entry(folder,dir);
            all.add(e);
            entries.put(dir.toLowerCase(Locale.ROOT),e);
        }
        worker.execute(this::loadNames);
    }

    /** Reads every bundled map name and variant in the background so hovering stays instant. */
    private void loadNames(){
        for(Entry e:all){
            String xml=readXml(e.path);
            List<String> names=namesOf(xml);
            String name=names.isEmpty()?"":names.get(0);
            // A variant, or the base map's own "default" world, has no XML of its own; the base map names it.
            if(name.isEmpty()){
                name=MapInfo.worldName(readXml(MapInfo.parent(e.path)),e.path);
                // Match the book's "Map Variant" line to this variant's own picture, not the base map's.
                if(!name.isEmpty())names=Collections.singletonList(name);
            }
            e.displayName=name.isEmpty()?null:name;
            e.lowerNames=normNames(names);
            // A folder without XML of its own shares the base map's teams and variants.
            String source=xml!=null?xml:readXml(MapInfo.parent(e.path));
            e.teamCount=teamCount(source);
            e.hasVariants=source!=null&&source.contains("<variant");
            // The base map's card then shows this world's picture, not a second pictureless card.
            if(xml==null&&e.path.endsWith("/default")&&MapInfo.declaresWorld(source,"default")){
                defaultWorlds.add(MapInfo.parent(e.path));
            }
        }
        namesReady=true;
    }

    /** 0 for free-for-all maps, the number of declared teams, or -1 when the XML says neither. */
    private static int teamCount(String xml){
        if(xml==null)return -1;
        int teams=0;
        for(int at=xml.indexOf("<team ");at>=0;at=xml.indexOf("<team ",at+6))teams++;
        if(teams>0)return teams;
        return xml.contains("<players")?0:-1;
    }

    private static final Set<String> defaultWorlds=ConcurrentHashMap.newKeySet();

    /** True when this map folder ships its picture in its own "default" world instead of beside its XML. */
    static boolean hasDefaultWorld(String path){
        String dir=relative(path);
        return dir!=null&&defaultWorlds.contains(dir);
    }

    private static List<String> namesOf(String xml){
        List<String> names=new ArrayList<>();
        if(xml==null)return names;
        for(Matcher m=NAME_TAG.matcher(xml);m.find();)names.add(m.group(1).trim());
        for(Matcher m=VARIANT_TAG.matcher(xml);m.find();)if(m.group(1)!=null)names.add(m.group(1).trim());
        return names;
    }

    private static String readXml(String dir){
        try(InputStream in=MapPreview.class.getResourceAsStream("/assets/otl/maps/"+dir+"/map.xml")){
            if(in==null)return null;
            java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
            byte[] buf=new byte[4096];
            int read;
            while((read=in.read(buf))>0)out.write(buf,0,read);
            return new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8);
        }catch(Exception ignored){return null;}
    }

    private static List<String> normNames(List<String> names){
        Set<String> unique=new LinkedHashSet<>();
        for(String name:names){String key=MapInfo.norm(name);if(key.length()>=2)unique.add(key);}
        return new ArrayList<>(unique);
    }

    private static String readMapName(String dir){
        List<String> names=namesOf(readXml(dir));
        if(!names.isEmpty())return names.get(0);
        return MapInfo.worldName(readXml(MapInfo.parent(dir)),dir);
    }

    /** Display name of a map folder, read from its map.xml (cached, backgrounded when not bundled). */
    static String displayName(String path){
        String dir=relative(path);
        if(dir==null)return "";
        Entry e=entries.get(dir.toLowerCase(Locale.ROOT));
        if(e!=null)return e.displayName==null?"":e.displayName;
        String cached=nameCache.get(dir);
        if(cached!=null)return cached;
        INSTANCE.requestDisplayName(dir);
        return "";
    }

    @SubscribeEvent public void draw(GuiScreenEvent.DrawScreenEvent.Post e){
        GuiScreen screen=e.gui;
        if(screen instanceof GuiScreenBook&&ServerScope.active())drawFavoriteStars(screen);
        if(!bookPreview())return;
        if(screen instanceof GuiChat){
            String query=chatQueryAt(screen,e.mouseX,e.mouseY);
            if(query==null)return;
            ResourceLocation texture=chatTexture(query);
            if(texture!=null)drawPreview(screen,e.mouseX,e.mouseY,texture,null);
            return;
        }
        if(!(screen instanceof GuiScreenBook))return;
        MapRemote.requestCatalog();
        Hover hit=hover(screen,e.mouseX,e.mouseY);
        if(hit==null)return;
        Entry entry=hit.entry;
        ResourceLocation texture=galleryTexture(entry.path+"/map.png");
        if(texture!=null)drawPreview(screen,e.mouseX,e.mouseY,texture,entry);
    }

    static String chatQuery(IChatComponent component){
        if(component==null||component.getChatStyle().getColor()!=EnumChatFormatting.GOLD)return null;
        ClickEvent click=component.getChatStyle().getChatClickEvent();
        if(click==null||(click.getAction()!=ClickEvent.Action.RUN_COMMAND&&click.getAction()!=ClickEvent.Action.SUGGEST_COMMAND))return null;
        String query=commandQuery(click.getValue());
        return query==null||query.isEmpty()?null:query;
    }

    static String chatQueryAt(GuiScreen screen,int mx,int my){
        if(!(screen instanceof GuiChat))return null;
        int scale=new ScaledResolution(MinecraftAccess.get()).getScaleFactor();
        // GuiNewChat hit testing takes display pixels, including Reliable Chat's scroll/offset handling.
        return chatQuery(MinecraftAccess.get().ingameGUI.getChatGUI().getChatComponent(mx*scale,MinecraftAccess.get().displayHeight-my*scale-1));
    }

    private final Set<String> chatPending=ConcurrentHashMap.newKeySet();
    ResourceLocation chatTexture(String query){
        String dir=chatMaps.get(query);
        if(dir==null){
            MapRemote.requestCatalog();
            dir=MapRemote.findDirectory(query,MapRemote.catalog);
            if(dir!=null)chatMaps.put(query,dir);
            else if(chatPending.add(query))MapRemote.lookup(query,map->{
                if(map!=null)chatMaps.put(query,map.dir);
                chatPending.remove(query);
            });
        }
        return dir==null?null:galleryTexture(dir+"/map.png");
    }

    /** Keyboard fallback; the registered client command also covers clicks and custom chat screens. */
    @SubscribeEvent public void chatKey(GuiScreenEvent.KeyboardInputEvent.Pre e){
        if(!(e.gui instanceof GuiChat))return;
        if(!Keyboard.getEventKeyState())return;
        int key=Keyboard.getEventKey();
        if(key!=Keyboard.KEY_RETURN&&key!=Keyboard.KEY_NUMPADENTER)return;
        String text=chatText(e.gui);
        // Lunar's chat bypasses the client command handler, so /maps is caught here too.
        if(text!=null&&text.trim().equalsIgnoreCase("/maps")){
            MinecraftAccess.get().displayGuiScreen(new MapGalleryScreen(null));
            e.setCanceled(true);
            return;
        }
        // Auto GG must ignore /map's "Playing X by Y" even when previews are off.
        if(commandQuery(text)!=null)noteMapCommand();
        if(!commandPreview())return;
        if(INSTANCE.queueCommand(text)){
            MinecraftAccess.get().ingameGUI.getChatGUI().addToSentMessages(text.trim());e.setCanceled(true);
        }
    }

    static boolean bookPreview(){return ServerScope.active()&&UtilitySettings.mapPreview;}
    static boolean commandPreview(){return bookPreview()&&UtilitySettings.previewOnCommand;}
    static String commandQuery(String text){
        if(text==null)return null;
        text=text.trim();
        if(text.equalsIgnoreCase("/map"))return "";
        if(text.length()<6||!text.regionMatches(true,0,"/map",0,4)||!Character.isWhitespace(text.charAt(4)))return null;
        String query=text.substring(5).trim();
        return query.isEmpty()?null:query;
    }
    boolean queueCommand(String text){
        if(!commandPreview())return false;
        String query=commandQuery(text);
        if(query==null)return false;
        pendingConnection=MinecraftAccess.get().getNetHandler();
        inputScreen=MinecraftAccess.get().currentScreen;
        pendingQuery=query.isEmpty()?null:query;responseTitle=null;commandScreen=null;
        waitingUntil=System.currentTimeMillis()+8000;lastResponseAt=0;
        // Keep the server command authoritative for aliases, variants and repository identity.
        MinecraftAccess.get().thePlayer.sendChatMessage(text.trim());
        return true;
    }

    static String serverQuery(String text){
        Matcher xml=XML_RESPONSE.matcher(text.trim());
        if(xml.matches())return (xml.group(1).equals("PublicMaps")?"PublicMaps/main/":"CommunityMaps/master/")+xml.group(2);
        Matcher playing=PLAYING_RESPONSE.matcher(text.trim());
        return playing.matches()?playing.group(1):null;
    }

    /** Remember a locally sent /map so its "Playing X by Y" reply is not mistaken for a match start. */
    static void noteMapCommand(){mapCommandAt=System.nanoTime();}

    /** A "Playing X by Y" line can be a map start or a /map reply; Auto GG must ignore the reply. */
    boolean commandReply(String text){return commandReply(text,true);}

    /** Read-only form so Bow Accuracy can ignore the same reply without consuming Auto GG's guard. */
    boolean commandReplyPending(String text){return commandReply(text,false);}

    private boolean commandReply(String text,boolean consume){
        if(serverQuery(text)==null)return false;
        if(waitingUntil!=0)return true;
        if(mapCommandAt!=0&&System.nanoTime()-mapCommandAt<5_000_000_000L){
            if(consume)mapCommandAt=0;
            return true;
        }
        return lastResponseAt!=0&&System.nanoTime()-lastResponseAt<1_000_000_000L;
    }

    @SubscribeEvent public void mapResponse(ClientChatReceivedEvent event){
        if(waitingUntil==0||!commandPreview())return;
        String text=ChatRules.plain(event.message.getUnformattedText());
        for(String line:text.split("[\\r\\n]+")){
            String query=serverQuery(line);
            if(query!=null){pendingQuery=query;waitingUntil=0;lastResponseAt=System.nanoTime();return;}
            if(RESPONSE_TITLE.matcher(line).matches())responseTitle=VERSION_SUFFIX.matcher(line.trim()).replaceAll("");
        }
    }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;
        if(pendingConnection!=MinecraftAccess.get().getNetHandler()||!commandPreview()){
            pendingQuery=null;waitingUntil=0;commandScreen=null;inputScreen=null;pendingConnection=null;return;
        }
        if(commandScreen==null&&waitingUntil!=0&&MinecraftAccess.get().currentScreen!=null&&MinecraftAccess.get().currentScreen!=inputScreen){pendingQuery=null;waitingUntil=0;inputScreen=null;return;}
        if(commandScreen!=null&&MinecraftAccess.get().currentScreen!=commandScreen){pendingQuery=null;waitingUntil=0;commandScreen=null;return;}
        if(waitingUntil!=0&&System.currentTimeMillis()>=waitingUntil){
            waitingUntil=0;
            if(commandScreen==null){
                pendingQuery=responseTitle;
                if(pendingQuery==null)ReliableChat.say(new net.minecraft.util.ChatComponentText("OTL: server did not identify the current map; use /map <name>."));
            }
        }
        if(pendingQuery!=null){
            String query=pendingQuery;pendingQuery=null;
            // GuiChat closes itself after sending; open on the next tick, not inside sendChatMessage.
            GuiScreen screen=new MapInfoScreen(query);MinecraftAccess.get().displayGuiScreen(screen);
            commandScreen=waitingUntil==0?null:screen;inputScreen=null;
        }
    }

    /** The chat input lives in a GuiTextField whose name is remapped on Lunar. */
    private static String chatText(GuiScreen screen){
        for(Class<?> c=screen.getClass();c!=null&&c!=Object.class;c=c.getSuperclass()){
            Field[] fields;
            try{fields=c.getDeclaredFields();}catch(Exception ignored){continue;}
            for(Field f:fields){
                if(!GuiTextField.class.isAssignableFrom(f.getType()))continue;
                try{
                    f.setAccessible(true);
                    Object value=f.get(screen);
                    if(value instanceof GuiTextField)return ((GuiTextField)value).getText();
                }catch(Exception ignored){}
            }
        }
        return null;
    }

    /** Preview texture for a downloaded (non-bundled) map. Decoded off the render thread. */
    static ResourceLocation fileTexture(String key,File file){
        return asyncTexture("f:"+key,"otl_"+key,()->{
            try(InputStream in=new java.io.FileInputStream(file)){return readSquare(in);}
        });
    }

    static ResourceLocation galleryTexture(String path){
        String full=path.endsWith("/map.png")?path.substring(0,path.length()-8):path;
        String dir=bundledDir(full);
        if(dir!=null)return asyncTexture("g:"+dir,"map_gallery_"+dir.replace('/','_'),()->{
            try(InputStream in=MapPreview.class.getResourceAsStream("/assets/otl/maps/"+dir+"/map.png")){
                return in==null?null:readSquare(in);
            }
        });
        String rel=relative(full);
        if(rel==null)return null;
        String remote=full.startsWith("PublicMaps/")?full:"CommunityMaps/master/"+rel;
        File file=MapRemote.preview(remote);
        return file==null?null:fileTexture(remote,file);
    }

    /** Bundled directory for a gallery path, with either repository prefix removed; null when not bundled. */
    static String relative(String path){
        if(path==null)return null;
        if(path.endsWith("/map.png"))path=path.substring(0,path.length()-8);
        for(String prefix:MapRemote.SOURCES)if(path.startsWith(prefix+"/")){path=path.substring(prefix.length()+1);break;}
        return path;
    }

    /** The bundled directory for a path, matched without case; null when the map is not in the jar. */
    static String bundledDir(String path){
        String dir=relative(path);
        if(dir==null)return null;
        Entry e=entries.get(dir.toLowerCase(Locale.ROOT));
        return e==null?null:e.path;
    }

    /** Decoded images waiting for their upload; a gallery scroll can outrun the render thread. */
    private static final int DECODE_LIMIT=48;
    private static final Map<String,BufferedImage> decoded=new java.util.LinkedHashMap<String,BufferedImage>(16,.75F,true){
        @Override protected boolean removeEldestEntry(Map.Entry<String,BufferedImage> eldest){return size()>DECODE_LIMIT;}
    };
    private static final Set<String> decoding=ConcurrentHashMap.newKeySet();
    /** A preview that fails a few times is dropped; a single transient miss must not blank it for the session. */
    private static final int DECODE_ATTEMPTS=3;
    private static final Map<String,Integer> decodeAttempts=new ConcurrentHashMap<>();

    /** Decodes on the map worker and uploads the texture on the next render frame. */
    private static ResourceLocation asyncTexture(String cacheKey,String name,java.util.concurrent.Callable<BufferedImage> source){
        synchronized(textures){
            ResourceLocation ready=textures.get(cacheKey);
            if(ready!=null)return ready;
        }
        int attempts=decodeAttempts.containsKey(cacheKey)?decodeAttempts.get(cacheKey):0;
        if(attempts>=DECODE_ATTEMPTS)return null;
        BufferedImage image;
        synchronized(decoded){image=decoded.remove(cacheKey);}
        if(image!=null){
            ResourceLocation r=MinecraftAccess.get().getTextureManager().getDynamicTextureLocation(name,new DynamicTexture(image));
            synchronized(textures){textures.put(cacheKey,r);}
            return r;
        }
        if(decoding.add(cacheKey))INSTANCE.worker.execute(()->{
            try{
                BufferedImage read=source.call();
                if(read==null){decodeAttempts.put(cacheKey,attempts+1);System.err.println("OTL: map preview unreadable for "+cacheKey);}
                else synchronized(decoded){decoded.put(cacheKey,read);}
            }catch(Exception e){decodeAttempts.put(cacheKey,attempts+1);System.err.println("OTL: map preview decode failed for "+cacheKey+": "+e);}
            finally{decoding.remove(cacheKey);}
        });
        return null;
    }

    // Keep these shared textures across reconnects; TextureManager still owns them.
    static BufferedImage readSquare(InputStream in) throws java.io.IOException {
        try(javax.imageio.stream.ImageInputStream stream=ImageIO.createImageInputStream(in)){
            if(stream==null)return null;
            Iterator<javax.imageio.ImageReader> readers=ImageIO.getImageReaders(stream);
            if(!readers.hasNext())return null;
            javax.imageio.ImageReader reader=readers.next();
            try{
                reader.setInput(stream);
                int w=reader.getWidth(0),h=reader.getHeight(0);
                if(w<=0||h<=0||w>2048||h>2048)throw new java.io.IOException("Map preview exceeds 2048 pixels");
                return square(reader.read(0));
            }finally{reader.dispose();}
        }
    }

    /** Center-crop to 1:1 so cards fill their square instead of showing black bars. */
    static BufferedImage square(BufferedImage image){
        if(image.getWidth()==image.getHeight())return image;
        int side=Math.min(image.getWidth(),image.getHeight());
        BufferedImage result=new BufferedImage(side,side,BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g=result.createGraphics();
        try{g.drawImage(image,-(image.getWidth()-side)/2,-(image.getHeight()-side)/2,null);}finally{g.dispose();}
        return result;
    }

    /** True when a gallery path is served from the jar, including catalog rows for bundled maps. */
    static boolean bundled(String path){
        return bundledDir(path)!=null;
    }

    /** Team count from map.xml: 0 for free-for-all, -1 when the XML defines neither. */
    static int teams(String path){
        String dir=relative(path);
        if(dir==null)return -1;
        Entry e=entries.get(dir.toLowerCase(Locale.ROOT));
        return e==null?-1:e.teamCount;
    }

    /** True when the bundled map's XML declares variant worlds (the site's "variants" edition). */
    static boolean hasVariants(String path){
        String dir=relative(path);
        if(dir==null)return false;
        Entry e=entries.get(dir.toLowerCase(Locale.ROOT));
        return e!=null&&e.hasVariants;
    }

    /** Bundled-only match for /map: variant names resolve to their parent map.xml. */
    static String findBundled(String text){
        if(text==null||text.isEmpty())return null;
        Hover hit=match(new Normalized(text),INSTANCE.all);
        return hit==null?null:hit.entry.path;
    }

    /**
     * Longest map or variant name found in the text; aliases beat shorter variants of other maps.
     * An entry scores for every name it matches, so "101 Rooms: Lifesteal" beats a map that only
     * shares the Lifesteal variant name instead of losing the tie to index order.
     */
    private static Hover match(Normalized normalized,List<Entry>... sources){
        Hover best=null;int bestScore=-1;
        for(List<Entry> source:sources)for(Entry entry:source){
            Iterable<String> keys=entry.lowerNames.isEmpty()?Collections.singletonList(entry.lowerFolder):entry.lowerNames;
            Hover entryBest=null;int score=0;
            for(String key:keys){
                int[] range=normalized.rangeNorm(key);
                if(range==null)continue;
                int len=range[1]-range[0];
                score+=len;
                if(entryBest==null||len>entryBest.len)entryBest=new Hover(entry,normalized.raw.substring(range[0],range[1]),range[0],len);
            }
            if(entryBest!=null&&(score>bestScore||score==bestScore&&entryBest.len>best.len)){best=entryBest;bestScore=score;}
        }
        return best;
    }

    /** Finds the map name under the cursor on the open book page. */
    Hover hover(GuiScreen screen,int mx,int my){
        if(!(screen instanceof GuiScreenBook))return null;
        List<?> lines=pageLines(screen);
        if(lines==null||lines.isEmpty())return null;
        FontRenderer font=MinecraftAccess.get().fontRendererObj;
        int rowHeight=font.FONT_HEIGHT;
        int rows=Math.min(128/rowHeight,lines.size());
        int left=(screen.width-192)/2+36,top=34;
        int offset=my-top;
        if(offset<0||offset>=rowHeight*rows+rows)return null;
        int row=offset/rowHeight;
        if(row<0||row>=lines.size())return null;
        // Rows past the drawn page cannot be hovered.
        if(row>=rows)return null;
        if(!(lines.get(row) instanceof IChatComponent))return null;
        String text=((IChatComponent)lines.get(row)).getUnformattedText();
        if(text==null||text.isEmpty())return null;
        List<String> catalog=MapRemote.catalog;
        if(hoverCatalog!=catalog){
            hoverCatalog=catalog;remoteEntries.clear();
            for(String dir:catalog)remoteEntries.add(new Entry(dir.substring(dir.lastIndexOf('/')+1),dir));
        }
        int visible=Math.min(lines.size(),rows);
        List<String> texts=new ArrayList<>(visible);
        for(int i=0;i<visible;i++){
            Object line=lines.get(i);
            texts.add(line instanceof IChatComponent?((IChatComponent)line).getUnformattedText():"");
        }
        // The book wraps a name wider than 116px onto the next row, so a long name is only
        // complete across two rows. Prefer the row alone, then the pair that spans the wrap.
        Hover best=matchWrapped(texts,row,row,row);
        if(best==null&&row>0)best=matchWrapped(texts,row-1,row,row);
        if(best==null&&row+1<visible)best=matchWrapped(texts,row,row+1,row);
        if(best==null)return null;
        int x0=left+font.getStringWidth(text.substring(0,best.start));
        int x1=x0+font.getStringWidth(text.substring(best.start,best.start+best.len));
        if(mx<x0||mx>x1)return null;
        return best;
    }

    /**
     * Matches a map across the given rows and keeps only the part of the name that sits on
     * hoverRow, so the caller can hit-test it with the hovered row's own text.
     */
    Hover matchWrapped(List<String> texts,int first,int last,int hoverRow){
        StringBuilder joined=new StringBuilder();
        List<int[]> where=new ArrayList<>();
        for(int r=first;r<=last;r++){
            if(r>first){joined.append(' ');where.add(null);}
            String text=texts.get(r);
            if(text==null)text="";
            for(int i=0;i<text.length();i++){joined.append(text.charAt(i));where.add(new int[]{r,i});}
        }
        Hover best=match(new Normalized(joined.toString()),all,remoteEntries);
        if(best==null)return null;
        int from=-1,to=-1;
        for(int i=best.start;i<best.start+best.len&&i<where.size();i++){
            int[] at=where.get(i);
            if(at==null||at[0]!=hoverRow)continue;
            if(from<0)from=at[1];
            to=at[1];
        }
        if(from<0)return null;
        String rowText=texts.get(hoverRow);
        return new Hover(best.entry,rowText.substring(from,to+1),from,to+1-from);
    }

    /** Catalog lookup by map or variant name for the vote screen (mouse-independent). Null when nothing matches. */
    static Entry resolveEntry(String text){
        if(text==null||text.isEmpty())return null;
        List<String> catalog=MapRemote.catalog;
        if(INSTANCE.hoverCatalog!=catalog){
            INSTANCE.hoverCatalog=catalog;INSTANCE.remoteEntries.clear();
            for(String dir:catalog)INSTANCE.remoteEntries.add(new Entry(dir.substring(dir.lastIndexOf('/')+1),dir));
        }
        Hover best=match(new Normalized(text),INSTANCE.all,INSTANCE.remoteEntries);
        return best==null?null:best.entry;
    }

    /** Match server separators/formatting without losing the original mouse-hit coordinates. */
    static int[] nameRange(String text,String name){
        return new Normalized(text).range(name);
    }

    /** One normalization per hovered line, shared by every candidate name. */
    private static final class Normalized {
        final String raw;final String normalized;final List<Integer> offsets=new ArrayList<>();
        Normalized(String text){
            raw=text;
            StringBuilder chars=new StringBuilder();
            for(int i=0;i<text.length();i++){
                char c=text.charAt(i);
                if(c=='\u00a7'&&i+1<text.length()){i++;continue;}
                if(Character.isLetterOrDigit(c)){chars.append(Character.toLowerCase(c));offsets.add(i);}
            }
            normalized=chars.toString();
        }
        int[] range(String name){return rangeNorm(MapInfo.norm(name));}
        /** Candidate names are already normalized (Entry keeps the normalized forms). */
        int[] rangeNorm(String key){
            if(key.length()<2)return null;
            for(int at=normalized.indexOf(key);at>=0;at=normalized.indexOf(key,at+1)){
                int start=offsets.get(at),end=offsets.get(at+key.length()-1)+1;
                String before=ChatRules.plain(raw.substring(0,start)),after=ChatRules.plain(raw.substring(end));
                if((before.isEmpty()||!Character.isLetterOrDigit(before.charAt(before.length()-1)))&&(after.isEmpty()||!Character.isLetterOrDigit(after.charAt(0))))return new int[]{start,end};
            }
            return null;
        }
    }

    /** The rendered page lines of the book screen, found by field type because names are remapped. */
    private static List<?> pageLines(GuiScreen screen){
        for(Class<?> c=screen.getClass();c!=null&&c!=Object.class;c=c.getSuperclass()){
            Field[] fields;
            try{fields=c.getDeclaredFields();}catch(Exception ignored){continue;}
            for(Field f:fields){
                if(!List.class.isAssignableFrom(f.getType()))continue;
                try{
                    f.setAccessible(true);
                    Object value=f.get(screen);
                    if(!(value instanceof List))continue;
                    List<?> list=(List<?>)value;
                    if(list.isEmpty())continue;
                    if(list.get(0) instanceof IChatComponent)return list;
                }catch(Exception ignored){}
            }
        }
        return null;
    }

    static final class PreviewBox {
        final int x,y,side;
        PreviewBox(int width,int height,int mx,int my,boolean large,int tooltipWidth,int tooltipHeight){
            this(width,height,mx,my,large,tooltipWidth,tooltipHeight,0,0);
        }
        PreviewBox(int width,int height,int mx,int my,boolean large,int tooltipWidth,int tooltipHeight,int above,int below){
            side=Math.max(1,Math.min(large?170:80,Math.min(width-8,height-8-above-below)));
            int full=side+above+below;
            int tx=mx+12,ty=Math.min(my-12,height-tooltipHeight-6);
            int extent=tooltipHeight>0?tooltipWidth:side;
            if(tx+extent+4>width)tx=mx-16-extent;
            int py=tooltipHeight>0?ty+tooltipHeight+8:ty;
            if(tooltipHeight>0&&py+full+4>height)py=ty-full-8;
            x=Math.max(4,Math.min(tx,width-side-4));
            y=Math.max(4,Math.min(py,height-full-4));
        }
    }

    static String voteTags(IChatComponent component){
        net.minecraft.event.HoverEvent hover=component==null?null:component.getChatStyle().getChatHoverEvent();
        if(hover==null||hover.getAction()!=net.minecraft.event.HoverEvent.Action.SHOW_TEXT)return "";
        Matcher tags=VOTE_TAGS.matcher(ChatRules.plain(hover.getValue().getUnformattedText()));
        return tags.find()?tags.group(1).trim():"";
    }
    static void star(int x,int y,int color){
        net.minecraft.client.renderer.GlStateManager.pushMatrix();
        net.minecraft.client.renderer.GlStateManager.translate(x,y,0);
        net.minecraft.client.renderer.GlStateManager.scale(2,2,1);
        MinecraftAccess.get().fontRendererObj.drawStringWithShadow("\u2605",0,0,color);
        net.minecraft.client.renderer.GlStateManager.popMatrix();
    }
    private String mode(String path){
        String saved=modes.get(path);if(saved!=null)return saved;
        if(!modePending.add(path))return "";
        worker.execute(()->{try{modes.put(path,readMode(path));}finally{modePending.remove(path);}});
        return "";
    }
    private String readMode(String path){
        String dir=path.startsWith("CommunityMaps/master/")?path.substring("CommunityMaps/master/".length()):path;
        String bundled=bundledDir(dir);
        MapInfo info;
        if(bundled!=null)info=MapInfo.read(bundled,true,null);
        else{
            java.io.File xml=new java.io.File(MapRemote.cacheDir(),path+"/map.xml");
            info=xml.isFile()?MapInfo.read(path,false,xml.getParentFile()):MapInfo.parse(null,path,false,null,id->null);
        }
        return info.gamemode;
    }
    private void requestDisplayName(String path){
        if(!namePending.add(path))return;
        worker.execute(()->{
            String name=readMapName(path);
            nameCache.put(path,name==null?"":name);
            // The gallery sorts on names, so a name that lands late has to reorder the list.
            nameVersion++;
            namePending.remove(path);
        });
    }
    private void drawFavoriteStars(GuiScreen screen){
        UtilitySettings.load();if(UtilitySettings.mapFavorites.isEmpty())return;
        List<?> lines=pageLines(screen);if(lines==null)return;
        FontRenderer font=MinecraftAccess.get().fontRendererObj;
        int left=(screen.width-192)/2+36;
        for(int row=0;row<Math.min(lines.size(),128/font.FONT_HEIGHT);row++){
            if(!(lines.get(row) instanceof IChatComponent))continue;
            String text=((IChatComponent)lines.get(row)).getUnformattedText();
            int end=-1;
            Normalized line=new Normalized(text);
            for(String path:UtilitySettings.mapFavorites){
                String name=displayName(path);
                if(name.isEmpty())name=path.substring(path.lastIndexOf('/')+1).replace('_',' ');
                int[] range=line.range(name);
                if(range!=null&&range[1]>end)end=range[1];
            }
            if(end<0)continue;
            int x=left+font.getStringWidth(text.substring(0,end))+2;
            if(!text.substring(end).trim().isEmpty())x=left+font.getStringWidth(text)+2;
            if(x+font.getStringWidth("\u2605")*2<=left+116)star(x,33+row*font.FONT_HEIGHT,0xFFFFD34F);
        }
    }
    private void drawPreview(GuiScreen screen,int mx,int my,ResourceLocation texture,Entry entry){
        IChatComponent component;
        if(screen instanceof GuiScreenBook)component=((GuiScreenBook)screen).func_175385_b(mx,my);
        else{
            int scale=new ScaledResolution(MinecraftAccess.get()).getScaleFactor();
            component=MinecraftAccess.get().ingameGUI.getChatGUI().getChatComponent(mx*scale,MinecraftAccess.get().displayHeight-my*scale-1);
        }
        int tooltipWidth=0,tooltipHeight=0;
        net.minecraft.event.HoverEvent hover=component==null?null:component.getChatStyle().getChatHoverEvent();
        if(hover!=null&&hover.getAction()==net.minecraft.event.HoverEvent.Action.SHOW_TEXT){
            String[] lines=hover.getValue().getFormattedText().split("\n");
            for(String line:lines)tooltipWidth=Math.max(tooltipWidth,MinecraftAccess.get().fontRendererObj.getStringWidth(line));
            tooltipHeight=8+(lines.length>1?2+(lines.length-1)*10:0);
        }
        String mode=entry==null?"":mode(entry.path),tags=entry==null?"":voteTags(component);
        int above=mode.isEmpty()?0:14,below=tags.isEmpty()?0:14;
        PreviewBox box=new PreviewBox(screen.width,screen.height,mx,my,UtilitySettings.largeMapPreview,tooltipWidth,tooltipHeight,above,below);
        int x=box.x,y=box.y,w=box.side,imageY=y+above;
        net.minecraft.client.renderer.GlStateManager.disableLighting();
        net.minecraft.client.renderer.GlStateManager.disableDepth();
        Gui.drawRect(x-4,y-4,x+w+4,y+w+above+below+4,0xF0100010);
        Gui.drawRect(x-3,y-3,x+w+3,y+w+above+below+3,0x505000FF);
        Gui.drawRect(x-2,y-2,x+w+2,y+w+above+below+2,0xF0100010);
        if(above>0)MinecraftAccess.get().fontRendererObj.drawStringWithShadow(MinecraftAccess.get().fontRendererObj.trimStringToWidth(mode,w-4),x+2,y+2,0xFFFFD34F);
        net.minecraft.client.renderer.GlStateManager.enableTexture2D();
        net.minecraft.client.renderer.GlStateManager.color(1f,1f,1f,1f);
        MinecraftAccess.get().getTextureManager().bindTexture(texture);
        Gui.drawModalRectWithCustomSizedTexture(x,imageY,0,0,w,w,w,w);
        if(below>0)MinecraftAccess.get().fontRendererObj.drawStringWithShadow(MinecraftAccess.get().fontRendererObj.trimStringToWidth(tags,w-4),x+2,imageY+w+3,0xFFCCCCCC);
        net.minecraft.client.renderer.GlStateManager.enableDepth();
    }

    static final class Hover{
        final Entry entry;final String label;final int start,len;
        Hover(Entry e,String l,int s,int n){entry=e;label=l;start=s;len=n;}
    }

    static final class Entry{
        final String folder,path;
        volatile String displayName;
        volatile List<String> lowerNames=Collections.emptyList();
        volatile int teamCount=-1;
        /** True when the map's XML declares variant worlds (the site's "variants" edition). */
        volatile boolean hasVariants;
        final String lowerFolder;
        Entry(String f,String p){folder=f;path=p;lowerFolder=MapInfo.norm(f);}
    }
}
