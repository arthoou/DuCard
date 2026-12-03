package com.arthou.ducard.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import java.util.*;
import java.util.function.Consumer;

final class LanguagePicker extends CanvasScreen {
    private final CanvasScreen parent;
    private final Consumer<String> choose;
    private final String selected;
    private String query="";
    private int page;
    private List<String> keys=List.of();
    private final List<ActionButton> buttons=new ArrayList<>();
    LanguagePicker(CanvasScreen parent,String selected,Consumer<String> choose) {super(parent.language);this.parent=parent;this.selected=selected;this.choose=choose;}
    @Override protected void init() {
        buttons.clear();
        var search=addRenderableWidget(new FlatEditBox(font,122,162,520,23,Component.literal(tr("search"))));
        search.setBordered(false);search.setHint(Component.literal(tr("search")));search.setMaxLength(64);
        search.setResponder(v->{query=v;page=0;refresh();});
        for(int i=0;i<8;i++) {final int at=i;buttons.add(button(112+(i%2)*278,198+(i/2)*41,264,"",()->{
            choose.accept(keys.get(page*8+at));minecraft.setScreen(parent);
        }));}
        button(112,365,48,"‹",()->{page=Math.max(0,page-1);refresh();});
        button(605,365,48,"›",()->{page++;refresh();});
        button(498,405,156,tr("back"),this::onClose);refresh();
    }
    private void refresh() {
        var languages=minecraft.getLanguageManager().getLanguages();var names=LanguageLabels.labels(languages);
        keys=languages.keySet().stream().filter(k->(k+names.get(k)+languages.get(k).name()+languages.get(k).region()).toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))).sorted().toList();
        page=Math.max(0,Math.min(page,Math.max(0,(keys.size()-1)/8)));
        for(int i=0;i<buttons.size();i++) {
            var b=buttons.get(i);int at=page*8+i;b.visible=at<keys.size();
            if(b.visible) {String key=keys.get(at);b.setMessage(Component.literal(names.get(key)));b.icon=LanguageLabels.flag(key);b.selected=selected.equals(key);}
        }
    }
    @Override void paint(GuiGraphics g,int mx,int my,float partial) {paintPanel(g,tr("spoken"),tr("search"));UiDraw.field(g,112,157,540,30);}
    @Override public void onClose() {minecraft.setScreen(parent);}
}
