package com.arthou.ducard.client;

import com.arthou.ducard.DuCard;
import com.arthou.ducard.data.Profile;
import com.arthou.ducard.data.IdentitySelections;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

final class SetupScreen extends CanvasScreen {
    private static final String[] TITLES={"welcome","spoken","subtitles","name","age","gender","pronouns","sexuality","nationality","photo","extras","privacy","review","complete"};
    private static final List<String> EXTRA=List.of("nickname","personality","biography","history");
    private record Choice(String id,String label,ResourceLocation icon) {}
    final Profile profile;
    boolean pending;
    private boolean introduced;
    private boolean dirty,capturing,captureNextTick,releasing;
    private long lastEdit,finishedSince;
    private String extra="nickname",query="",customKey="";
    private int page;
    private int reviewScroll,reviewHeight;
    private List<Choice> choices=List.of();
    private final List<ActionButton> cards=new ArrayList<>();
    private ActionButton pageBack,pageNext,continueButton,changeSkinButton;
    private EditBox custom,searchBox;
    private ActionButton backToFlags;
    private boolean customMode;
    private final PhotoTexture portrait=new PhotoTexture();
    private float rotation,zoom=85,framing;

    SetupScreen(Profile profile) {super(profile.stage<=2?"en_us":profile.spoken);this.profile=profile;}
    @Override protected void init() {
        cards.clear();
        custom=null;searchBox=null;pageBack=null;pageNext=null;backToFlags=null;changeSkinButton=null;
        int s=profile.stage;
        if(s!=Profile.COMPLETE_STAGE) {
            if(s>0)button(400,405,85,tr("back"),()->advance("back"));
            continueButton=button(s==0?324:493,s==0?372:405,s==0?192:175,tr(s==0?"start":s==Profile.REVIEW_STAGE?"confirm":"next"),()->advance(s==Profile.REVIEW_STAGE?"finish":"next"));
            continueButton.primary=true;
        }
        if(s==1||s==2)languageChoices();
        else if(s==3||s==4)textInput(s==3?"name":"age",112,211,540,35);
        else if(s==5) {
            choices=List.of(choice("male","male","gender/male"),choice("female","female","gender/female"),choice("non_binary","non_binary","flags/pride/non_binary"),choice("","private","gender/private"));
            buildCards(false);
        }else if(s==6) {
            choices=List.of(new Choice("He/Him","He/Him",null),new Choice("She/Her","She/Her",null),new Choice("They/Them","They/Them",null),new Choice("any",tr("any"),null),new Choice("other",tr("other"),null),new Choice("",tr("private"),null));
            buildCards(false);customInput("pronouns");
        }else if(s==7) {
            prideChoices();search();buildCards(true);customInput("sexuality");
            backToFlags=button(112,273,264,tr("back_flags"),()->{customMode=false;custom.visible=false;refreshCards();});refreshCards();
        }else if(s==8)countryChoices();
        else if(s==9)photoControls();
        else if(s==10)extraControls();
        else if(s==11)privacyChoices();
        else if(s==Profile.REVIEW_STAGE) {
            button(112,343,145,tr("edit"),()->{profile.stage=3;DuCardClient.send("edit",Map.of());});
            button(267,343,145,tr("photo"),()->jumpBackToPhoto());
        }
        // init() also runs on window resize and when a tab rebuilds the widgets: speak once per screen only.
        if(!introduced) {
            introduced=true;
            narration.speak(Profile.STAGES.get(s),profile.spoken,profile.subtitles,s<=2);
            if(s==3) {
                var result=NexelBridge.apply(profile.spoken,profile.subtitles);
                status=tr(result==NexelBridge.Result.APPLIED?"nexel_ok":result==NexelBridge.Result.MISSING?"no_nexel":"nexel_error");
            }
        }
    }
    private Choice choice(String id,String label,String image) {return new Choice(id,tr(label),DuCard.id("textures/"+image+".png"));}
    private void changed() {dirty=true;lastEdit=System.nanoTime();status=tr("saving");}
    private EditBox textInput(String key,int x,int y,int w,int h) {
        var box=new FlatEditBox(font,x,y,w,h,Component.literal(tr(key)));
        box.setMaxLength(Profile.LIMITS.get(key));box.setBordered(false);box.setTextColor(UiDraw.INK);
        box.setValue(profile.fields.getOrDefault(key,""));
        if(key.equals("age"))box.setFilter(v->v.matches("[0-9]{0,4}"));
        box.setResponder(v->{if(v.isEmpty())profile.fields.remove(key);else profile.fields.put(key,v);changed();if(key.equals("pronouns")||key.equals("sexuality"))refreshCards();});
        addRenderableWidget(box);return box;
    }
    private void customInput(String key) {
        customKey=key;
        String current=profile.fields.getOrDefault(key,"");
        customMode=profile.stage==7&&!current.isEmpty()&&IdentitySelections.values(current).stream().anyMatch(v->choices.stream().noneMatch(c->c.id.equals(v)));
        custom=textInput(key,122,profile.stage==7?222:351,520,20);
        custom.setHint(Component.literal(tr("custom")));
        custom.visible=profile.stage==6||customMode;
    }
    private void prideChoices() {
        var all=new ArrayList<Choice>();all.add(new Choice("straight",tr("straight"),null));
        try(var reader=minecraft.getResourceManager().openAsReader(DuCard.id("pride-flags.json"))) {
            for(String id:DuCard.JSON.fromJson(reader,String[].class))all.add(choice(id,id,"flags/pride/"+id));
        }catch(Exception ex) {DuCard.LOG.error("Could not load pride flag list",ex);}
        all.add(new Choice("other",tr("other"),null));all.add(new Choice("",tr("private"),null));choices=all;
    }
    private void languageChoices() {
        var preferred=List.of("en_us","pt_br","es_es","fr_fr","de_de");
        var all=new ArrayList<Choice>();
        var languages=minecraft.getLanguageManager().getLanguages();var names=LanguageLabels.labels(languages);
        languages.forEach((code,info)->all.add(new Choice(code,names.get(code),LanguageLabels.flag(code))));
        all.sort(Comparator.comparingInt((Choice c)->preferred.contains(c.id)?preferred.indexOf(c.id):100).thenComparing(c->c.label));
        choices=all;search();buildCards(true);
    }
    private void countryChoices() {
        var all=new ArrayList<Choice>();var locale=Locale.forLanguageTag(language.replace('_','-'));
        for(String code:Locale.getISOCountries()) {
            String label=new Locale.Builder().setRegion(code).build().getDisplayCountry(locale);
            all.add(new Choice(code,label,DuCard.id("textures/flags/countries/"+code.toLowerCase(Locale.ROOT)+".png")));
        }
        all.sort(Comparator.comparing(c->c.label));choices=all;search();buildCards(true);
    }
    private void privacyChoices() {
        var all=new ArrayList<Choice>();
        for(String key:List.of("name","age","gender","pronouns","sexuality","nationality","photo","nickname","personality","biography","history"))
            if(profile.fields.containsKey(key))all.add(new Choice(key,tr(key),null));
        choices=all;buildCards(true);
    }
    private void search() {
        var search=new FlatEditBox(font,122,158,520,21,Component.literal(tr("search")));searchBox=search;
        search.setBordered(false);search.setHint(Component.literal(tr("search")));search.setTextColor(UiDraw.INK);search.setMaxLength(64);
        search.setValue(query);
        search.setResponder(v->{query=v;page=0;refreshCards();});addRenderableWidget(search);
    }
    private List<Choice> filtered() {
        String q=query.toLowerCase(Locale.ROOT);
        return choices.stream().filter(c->c.label.toLowerCase(Locale.ROOT).contains(q)||c.id.toLowerCase(Locale.ROOT).contains(q)).toList();
    }
    private void buildCards(boolean paged) {
        int top=profile.stage==1||profile.stage==2||profile.stage==7||profile.stage==8?190:166;
        for(int i=0;i<8;i++) {
            final int index=i;
            var b=new ActionButton(112+(i%2)*278,top+(i/2)*40,264,34,"",()->select(index));
            cards.add(addRenderableWidget(b));
        }
        if(paged) {
            pageBack=button(112,358,45,"‹",()->{page=Math.max(0,page-1);refreshCards();});
            pageNext=button(603,358,45,"›",()->{page++;refreshCards();});
        }
        refreshCards();
    }
    private String selected() {
        if((profile.stage==6||profile.stage==7)&&customMode)return "other";
        return switch(profile.stage) {case 1->profile.spoken;case 2->profile.subtitles;case 5->profile.fields.getOrDefault("gender","");case 6->profile.fields.getOrDefault("pronouns","");case 7->profile.fields.getOrDefault("sexuality","");case 8->profile.fields.getOrDefault("nationality","");default->"";};
    }
    private void refreshCards() {
        var list=filtered();page=Math.max(0,Math.min(page,Math.max(0,(list.size()-1)/8)));
        for(int i=0;i<cards.size();i++) {
            var b=cards.get(i);int at=page*8+i;b.visible=at<list.size()&&!(profile.stage==7&&customMode);if(!b.visible)continue;
            var c=list.get(at);b.icon=c.icon;
            if(profile.stage==6||profile.stage==7) {
                String value=profile.fields.getOrDefault(profile.stage==6?"pronouns":"sexuality","");
                b.selected=c.id.isEmpty()?IdentitySelections.values(value).isEmpty():c.id.equals("other")?
                    IdentitySelections.values(value).stream().anyMatch(v->choices.stream().noneMatch(x->x.id.equals(v))):IdentitySelections.contains(value,c.id);
            } else b.selected=profile.stage==11?profile.visible.contains(c.id):c.id.equals(selected());
            b.setMessage(Component.literal(c.label+(profile.stage==11?" · "+tr(b.selected?"public":"hidden"):"")));
        }
        if(pageBack!=null){pageBack.active=page>0;pageBack.visible=!(profile.stage==7&&customMode);}
        if(pageNext!=null){pageNext.active=(page+1)*8<list.size();pageNext.visible=!(profile.stage==7&&customMode);}
        if(searchBox!=null)searchBox.visible=!(profile.stage==7&&customMode);
        if(backToFlags!=null)backToFlags.visible=customMode;
    }
    private void select(int index) {
        var c=filtered().get(page*8+index);
        if(profile.stage==11) {if(!profile.visible.add(c.id))profile.visible.remove(c.id);}
        else if(profile.stage==1)profile.spoken=c.id;
        else if(profile.stage==2)profile.subtitles=c.id;
        else {
            String key=switch(profile.stage){case 5->"gender";case 6->"pronouns";case 7->"sexuality";case 8->"nationality";default->throw new IllegalStateException();};
            if(c.id.equals("other")) {if(custom!=null){customMode=true;custom.visible=true;setFocused(custom);}}
            else {
                String value=c.id;
                if(profile.stage==6||profile.stage==7) {
                    try {value=IdentitySelections.toggle(key,profile.fields.getOrDefault(key,""),c.id);}
                    catch(IllegalArgumentException limit) {status=tr("selection_limit");return;}
                }
                customMode=false;if(value.isEmpty())profile.fields.remove(key);else profile.fields.put(key,value);
                if(custom!=null){custom.setValue(value);custom.visible=profile.stage==6;}
            }
        }
        changed();refreshCards();
    }
    Map<String,Object> body() {
        var fields=new LinkedHashMap<>(profile.fields);
        // Empty values explicitly clear old selections on both server transports.
        for(String key:List.of("gender","pronouns","sexuality"))fields.putIfAbsent(key,"");
        return Map.of("stage",profile.stage,"fields",fields,"spoken",profile.spoken,"subtitles",profile.subtitles,"visible",profile.visible);
    }
    private void advance(String action) {
        if(pending||capturing)return;
        pending=true;dirty=false;DuCardClient.send(action,body());
    }
    private void jumpBackToPhoto() {DuCardClient.send("photo",body());}
    private void photoControls() {
        button(313,184,42,"−",()->rotation-=30);button(495,184,42,"+",()->rotation+=30);
        button(313,235,42,"−",()->zoom=Math.max(45,zoom-10));button(495,235,42,"+",()->zoom=Math.min(150,zoom+10));
        button(313,286,42,"−",()->framing=Math.max(-.6F,framing-.1F));button(495,286,42,"+",()->framing=Math.min(.6F,framing+.1F));
        boolean hasSkinManager = SkinManagerBridge.installed();
        String photoLabel = tr(profile.fields.containsKey("photo") ? "retake" : "capture");
        button(313,339,hasSkinManager ? 126 : 224,photoLabel,() -> {
            if (pending || capturing) return;
            capturing = true;
            captureNextTick = true;
            status = tr("photo_wait");
        });
        if (hasSkinManager) {
            changeSkinButton = button(451,339,132,tr("change_skin"),() -> {
                if (!pending && !capturing && !SkinManagerBridge.open(this)) status = tr("skin_manager_error");
            });
        }
    }
    private void extraControls() {
        for(int i=0;i<EXTRA.size();i++) {
            String key=EXTRA.get(i);
            var b=button(112+i*108,168,102,tr(key),()->{extra=key;clearWidgets();init();});b.selected=extra.equals(key);
        }
        if(extra.equals("nickname")) {
            var nick=textInput("nickname",122,207,520,34);nick.setHint(Component.literal(tr("nickname")));return;
        }
        var box=new FlatTextArea(font,122,216,520,130,Component.literal(tr(extra)),Component.literal(tr(extra)));
        box.setCharacterLimit(Profile.LIMITS.get(extra));box.setValue(profile.fields.getOrDefault(extra,""));
        String key=extra;box.setValueListener(value->{if(value.isEmpty())profile.fields.remove(key);else profile.fields.put(key,value);changed();});addRenderableWidget(box);
    }
    @Override public void tick() {
        if(dirty&&!pending&&System.nanoTime()-lastEdit>700_000_000L) {dirty=false;DuCardClient.send("draft",body());}
        if(captureNextTick) {
            captureNextTick=false;
            PhotoCapture.take(this,112,167,168,204,value->{
                capturing=false;if(minecraft.screen!=this)return;profile.fields.put("photo",value);changed();status=tr("photo_ready");
            },ex->{capturing=false;status=tr("photo_error");});
        }
        if(profile.stage==Profile.COMPLETE_STAGE&&narration.clock.finished()) {
            if(finishedSince==0)finishedSince=System.nanoTime();
            if(!releasing&&System.nanoTime()-finishedSince>900_000_000L){releasing=true;DuCardClient.send("release",Map.of());}
        }
        if(continueButton!=null)continueButton.active=!pending&&!capturing;
        if(changeSkinButton!=null)changeSkinButton.active=!pending&&!capturing;
    }
    @Override void paint(GuiGraphics g,int mx,int my,float partial) {
        int s=profile.stage;
        if(s==0||s==Profile.COMPLETE_STAGE) {
            g.drawCenteredString(font,"DUCARD",420,88,UiDraw.MINT);
            g.drawCenteredString(font,tr(TITLES[s]),420,108,UiDraw.INK);return;
        }
        paintPanel(g,tr(TITLES[s]),tr(s==7?"sexuality_multiple":s>=3&&s<=10?"fiction":s==11?"visible_help":"setup"));
        UiDraw.round(g,108,148,552,2,1,0xFF222936);
        UiDraw.round(g,108,148,(int)(552*(s/(double)Profile.REVIEW_STAGE)),2,1,UiDraw.MINT);
        g.drawString(font,String.format(Locale.ROOT,"%02d / %02d",s,Profile.REVIEW_STAGE),610,88,UiDraw.MUTED,false);
        if(s==1||s==2||s==7&&!customMode||s==8)UiDraw.field(g,112,153,540,28);
        if(s==3||s==4) {
            g.drawString(font,tr(s==3?"name":"age"),112,190,UiDraw.MUTED,false);
            UiDraw.field(g,104,207,556,42);
            g.drawString(font,tr("limit")+": "+Profile.LIMITS.get(s==3?"name":"age"),112,264,UiDraw.MUTED,false);
        }
        if(s==6) {
            g.drawString(font,tr("pronouns_multiple"),112,310,UiDraw.MUTED,false);
            UiDraw.field(g,112,344,540,28);
        }
        if(s==7&&customMode){g.drawString(font,tr("custom"),112,195,UiDraw.MUTED,false);UiDraw.field(g,112,214,540,34);}
        if(s==9) {
            UiDraw.round(g,112,167,168,204,10,0xFF1E2430);
            if(minecraft.player!=null) {
                UiDraw.scissor(g,112,167,280,371);
                renderPlayer(g,196,269,Math.max(1,(int)zoom),framing,rotation);
                g.disableScissor();
            }
            g.drawString(font,tr("rotate"),369,195,UiDraw.INK,false);g.drawString(font,tr("zoom"),369,246,UiDraw.INK,false);g.drawString(font,tr("framing"),369,297,UiDraw.INK,false);
        }
        if(s==10) {
            boolean single=extra.equals("nickname");
            UiDraw.field(g,112,207,540,single?34:152);
            g.drawString(font,tr("limit")+": "+Profile.LIMITS.get(extra),112,single?249:364,UiDraw.MUTED,false);
        }
        if(s==11)g.drawString(font,tr("no_nameplates"),112,342,UiDraw.MUTED,false);
        if(s==Profile.REVIEW_STAGE)reviewHeight=CardScreen.drawCard(g,font,profile,portrait,112,160,548,172,false,reviewScroll);
        if(pageNext!=null&&pageNext.visible)g.drawCenteredString(font,(page+1)+" / "+Math.max(1,(filtered().size()+7)/8)+(s==7?" · "+choices.size()+" "+tr("options"):""),380,367,UiDraw.MUTED);
    }
    @Override void paintDucky(GuiGraphics g) {
        boolean intro=profile.stage==0,ending=profile.stage==Profile.COMPLETE_STAGE;
        double t=ending?Math.min(1,(System.nanoTime()-opened)/700_000_000.0):DuCardClient.cornerSince==0?1:Math.min(1,(System.nanoTime()-DuCardClient.cornerSince)/700_000_000.0);
        t=t*t*(3-2*t);
        if(intro)t=0;else if(ending)t=1-t;
        int size=(int)(194+(108-194)*t),x=(int)(323+(714-323)*t),y=(int)(151+(352-151)*t);
        float opacity=finishedSince==0?1:Math.max(0,1-(System.nanoTime()-finishedSince)/600_000_000F);
        int alpha=(int)(255*opacity);
        UiDraw.texture(g,DuCard.id("textures/ducky/"+(narration.mouthOpen()?"open":"closed")+".png"),x,y,size,size,(alpha<<24)|0xFFFFFF);
    }
    /** The player at a fixed, upright pose turned by yaw degrees (the stock helper follows the mouse and tilts). */
    private void renderPlayer(GuiGraphics g,float cx,float cy,int scale,float yOffset,float yaw) {
        var e=minecraft.player;
        float body=e.yBodyRot,yRot=e.getYRot(),xRot=e.getXRot(),head=e.yHeadRot,headO=e.yHeadRotO;
        float bodyO=e.yBodyRotO,yRotO=e.yRotO,xRotO=e.xRotO;
        e.yBodyRot=180+yaw;e.yBodyRotO=e.yBodyRot;e.setYRot(180+yaw);e.yRotO=e.getYRot();e.setXRot(0);e.xRotO=0;e.yHeadRot=e.getYRot();e.yHeadRotO=e.getYRot();
        var offset=new org.joml.Vector3f(0,e.getBbHeight()/2F+yOffset,0);
        InventoryScreen.renderEntityInInventory(g,cx,cy,scale/e.getScale(),offset,new org.joml.Quaternionf().rotateZ((float)Math.PI),null,e);
        e.yBodyRot=body;e.yBodyRotO=bodyO;e.setYRot(yRot);e.yRotO=yRotO;e.setXRot(xRot);e.xRotO=xRotO;e.yHeadRot=head;e.yHeadRotO=headO;
    }
    @Override void paintOverlay(GuiGraphics g) {
        if(finishedSince>0) {
            int alpha=(int)(255*Math.max(0,Math.min(1,(System.nanoTime()-finishedSince-350_000_000L)/500_000_000.0)));
            if(alpha>0)g.fill(0,0,width,height,alpha<<24);
        }
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        if(profile.stage==Profile.REVIEW_STAGE) {reviewScroll=Math.max(0,Math.min(Math.max(0,reviewHeight-152),reviewScroll+(int)(-dy*25)));return true;}
        if(pageNext!=null&&uy(y)>150&&uy(y)<390) {page+=(dy<0?1:-1);refreshCards();return true;}
        return super.mouseScrolled(x,y,dx,dy);
    }
    @Override public void onClose() {
        if(!pending) {if(dirty)DuCardClient.send("draft",body());dirty=false;}
        if(profile.setupLocked)minecraft.setScreen(new PauseScreen(true));else super.onClose();
    }
    @Override public void removed() {portrait.close();super.removed();}
}
