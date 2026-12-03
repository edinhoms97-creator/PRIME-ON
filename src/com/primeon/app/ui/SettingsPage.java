package com.primeon.app.ui;

import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.primeon.app.App;
import com.primeon.app.model.Category;
import com.primeon.app.model.History;
import com.primeon.app.model.Profile;
import com.primeon.app.model.Settings;
import com.primeon.app.model.UserInfo;
import com.primeon.app.net.Repository;
import com.primeon.app.net.UpdateChecker;

import java.util.ArrayList;
import java.util.List;

/**
 * Config screen: the same shell as the catalogue (section rows on the left, options on the
 * right over the dark backdrop), so the settings share the monochrome visual language.
 */
public class SettingsPage extends ShellPage {

    private static final String[] SECTIONS = {
            "PERFIL", "REPRODUÇÃO", "CATEGORIAS", "DADOS", "ATUALIZAÇÕES", "SOBRE"
    };

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final LinearLayout rows;
    private final List<Category> categories = new ArrayList<Category>();

    private Profile profile;
    private UserInfo info;
    private boolean infoLoading;
    private int section;

    public SettingsPage(HomeActivity home) {
        super(home, TopBar.SECTION_NONE, "Config", false);
        header.setMenuVisible(false);
        header.setSearchVisible(false);

        ScrollView scroll = new ScrollView(home);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        scroll.setPadding(Ui.px(3), 0, Ui.px(5.4f), Ui.px(8));
        rows = Ui.column(home);
        rows.setFocusable(false);
        scroll.addView(rows, new FrameLayout.LayoutParams(MATCH, WRAP));
        content.addView(scroll, Ui.lp(MATCH, 0, 1f));

        for (int i = 0; i < SECTIONS.length; i++) {
            categories.add(new Category(String.valueOf(i), SECTIONS[i]));
        }
        sidebar.setCategories(categories);
    }

    public void onShow() {
        profile = Repository.get(home).profile();
        // keep the section the user was on
        sidebar.updateCategories(categories);
        sidebar.setSelected(section);
        render();
    }

    public void onProfileChanged() {
        info = null;
        infoLoading = false;
        profile = Repository.get(home).profile();
    }

    public void onCategory(int index) {
        section = index;
        sidebar.setSelected(index);
        render();
    }

    // ------------------------------------------------------------------ rows

    private void addRow(String label, String value, String description,
                        View.OnClickListener click) {
        LinearLayout card = Ui.column(home);
        card.setPadding(Ui.px(10), Ui.px(6), Ui.px(10), Ui.px(6));
        LinearLayout line = Ui.row(home);
        TextView labelView = Ui.label(home, label, 9.6f, Ui.TEXT, false);
        line.addView(labelView, Ui.lp(0, WRAP, 1f));
        TextView valueView = Ui.label(home, value, 9.2f, Ui.TEXT_DIM, false);
        valueView.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams valueParams = Ui.lp(WRAP, WRAP);
        valueParams.leftMargin = Ui.px(10);
        line.addView(valueView, valueParams);
        card.addView(line, Ui.lp(MATCH, WRAP));
        if (description != null && description.length() > 0) {
            TextView descriptionView = Ui.label(home, description, 7.6f, Ui.TEXT_FAINT, false);
            Ui.ellipsize(descriptionView, 2);
            LinearLayout.LayoutParams descriptionParams = Ui.lp(MATCH, WRAP);
            descriptionParams.topMargin = Ui.px(3);
            card.addView(descriptionView, descriptionParams);
        }

        FrameLayout wrap = new FrameLayout(home);
        wrap.setBackground(Ui.shape(Ui.GLASS, 3, 0, 0));
        wrap.addView(card, new FrameLayout.LayoutParams(MATCH, WRAP));
        View border = new View(home);
        border.setBackground(Ui.shape(0x00000000, 3, Color.WHITE, 1.6f));
        border.setVisibility(View.GONE);
        wrap.addView(border, new FrameLayout.LayoutParams(MATCH, MATCH));
        if (click != null) {
            Ui.focusable(wrap, border);
            wrap.setOnClickListener(click);
        }
        LinearLayout.LayoutParams params = Ui.lp(MATCH, WRAP);
        params.bottomMargin = Ui.px(5);
        rows.addView(wrap, params);
    }

    private static String onOff(boolean value) {
        return value ? "Ativado" : "Desativado";
    }

    private void render() {
        header.setTitle(SECTIONS[section], false);
        rows.removeAllViews();
        switch (section) {
            case 0:
                renderProfile();
                break;
            case 1:
                renderPlayback();
                break;
            case 2:
                renderCategories();
                break;
            case 3:
                renderData();
                break;
            case 4:
                renderUpdates();
                break;
            default:
                renderAbout();
                break;
        }
        if (rows.getChildCount() > 0) {
            final View first = rows.getChildAt(0);
            first.post(new Runnable() {
                public void run() {
                    if (first.isFocusable()) {
                        first.requestFocus();
                    }
                }
            });
        }
    }

    private void renderProfile() {
        final String name = profile == null ? "Nenhum perfil" : profile.name;
        addRow("Perfil ativo", name, "Toque para trocar ou cadastrar um perfil",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        home.openProfiles();
                    }
                });
        addRow("Servidor", profile == null ? "—" : profile.shortHost(), null, null);
        addRow("Usuário", profile == null ? "—" : profile.username, null, null);
        String status = "Toque para consultar";
        if (infoLoading) {
            status = "Consultando…";
        } else if (info != null) {
            status = info.active() ? "Ativo" : ("Inativo (" + info.status + ")");
            String exp = info.expDateFormatted();
            if (exp.length() > 0) {
                status += " • expira em " + exp;
            }
        }
        addRow("Status da assinatura", status, null, new View.OnClickListener() {
            public void onClick(View v) {
                authenticate();
            }
        });
        addRow("Conexões ativas", info == null ? "—"
                        : info.activeConnections + " de " + info.maxConnections, null, null);
        addRow("Atualizar listas", "Recarregar",
                "Busca novamente canais, filmes e séries no servidor", new View.OnClickListener() {
                    public void onClick(View v) {
                        home.reloadAll();
                        toast("Listas atualizadas.");
                    }
                });
    }

    private void authenticate() {
        if (infoLoading) {
            return;
        }
        infoLoading = true;
        render();
        Repository.get(home).authenticate(new Call<UserInfo>() {
            public void onResult(UserInfo result) {
                infoLoading = false;
                info = result;
                if (section == 0) {
                    render();
                }
            }

            public void onError(String message) {
                infoLoading = false;
                info = null;
                toast(message);
                if (section == 0) {
                    render();
                }
            }
        });
    }

    private void renderPlayback() {
        addRow("Tela (proporção)", Settings.ASPECT_NAMES[Settings.aspect(home)],
                "Ajustar, Preencher, Ampliar, 16:9 ou 4:3", new View.OnClickListener() {
                    public void onClick(View v) {
                        home.showMenu("Tela", Settings.ASPECT_NAMES, Settings.aspect(home),
                                new BaseActivity.MenuCallback() {
                                    public void onSelect(int index) {
                                        Settings.setAspect(home, index);
                                        render();
                                    }
                                });
                    }
                });
        addRow("Reconectar automaticamente", onOff(Settings.autoReconnect(home)),
                "Tenta novamente quando a conexão cai", new View.OnClickListener() {
                    public void onClick(View v) {
                        Settings.setAutoReconnect(home, !Settings.autoReconnect(home));
                        render();
                    }
                });
        addRow("Continuar de onde parou", onOff(Settings.resume(home)),
                "Retoma filmes e episódios na posição salva", new View.OnClickListener() {
                    public void onClick(View v) {
                        Settings.setResume(home, !Settings.resume(home));
                        render();
                    }
                });
        final int audioIndex = Settings.indexOf(Settings.LANG_CODES, Settings.audioLanguage(home));
        addRow("Idioma de áudio", Settings.LANG_NAMES[audioIndex], null,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        home.showMenu("Idioma de áudio", Settings.LANG_NAMES, audioIndex,
                                new BaseActivity.MenuCallback() {
                                    public void onSelect(int index) {
                                        Settings.setAudioLanguage(home, Settings.LANG_CODES[index]);
                                        render();
                                    }
                                });
                    }
                });
        final int subIndex = Settings.indexOf(Settings.LANG_CODES, Settings.subtitleLanguage(home));
        addRow("Idioma de legenda", Settings.SUB_LANG_NAMES[subIndex], null,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        home.showMenu("Idioma de legenda", Settings.SUB_LANG_NAMES, subIndex,
                                new BaseActivity.MenuCallback() {
                                    public void onSelect(int index) {
                                        Settings.setSubtitleLanguage(home, Settings.LANG_CODES[index]);
                                        render();
                                    }
                                });
                    }
                });
        addRow("Arte em tons de cinza", onOff(Settings.grayArt(home)),
                "Mostra pôsteres, logos e fundos em preto e branco", new View.OnClickListener() {
                    public void onClick(View v) {
                        Settings.setGrayArt(home, !Settings.grayArt(home));
                        render();
                    }
                });
    }

    private void renderCategories() {
        addRow("Ocultar categorias adultas", onOff(Settings.hideAdult(home)),
                "Categorias protegidas (ícone de chave) deixam de aparecer",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        Settings.setHideAdult(home, !Settings.hideAdult(home));
                        home.reloadAll();
                        render();
                    }
                });
    }

    private void renderData() {
        addRow("Limpar histórico", "Apagar",
                "Remove o histórico e os pontos de retomada deste perfil",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        home.showDialog("Limpar histórico",
                                "O histórico e os pontos de retomada deste perfil serão apagados.",
                                "APAGAR", "CANCELAR", new View.OnClickListener() {
                                    public void onClick(View v2) {
                                        History.clear(home, home.profileId());
                                        toast("Histórico apagado.");
                                    }
                                });
                    }
                });
        addRow("Limpar Watch List", "Apagar", "Remove todos os itens salvos deste perfil",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        home.showDialog("Limpar Watch List",
                                "Todos os itens da Watch List deste perfil serão apagados.", "APAGAR",
                                "CANCELAR", new View.OnClickListener() {
                                    public void onClick(View v2) {
                                        History.clearWatchList(home, home.profileId());
                                        home.reloadAll();
                                        toast("Watch List apagada.");
                                    }
                                });
                    }
                });
    }

    private void renderUpdates() {
        addRow("Verificar atualizações", "Agora", null, new View.OnClickListener() {
            public void onClick(View v) {
                home.showNotifications();
            }
        });
        addRow("Verificação automática", onOff(Settings.autoUpdate(home)),
                "Consulta o GitHub ao abrir o aplicativo", new View.OnClickListener() {
                    public void onClick(View v) {
                        Settings.setAutoUpdate(home, !Settings.autoUpdate(home));
                        render();
                    }
                });
        addRow("Origem das atualizações", "GitHub", App.DEFAULT_UPDATE_URL,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        home.showDialog("Atualizações",
                                "As versões são publicadas em:\n" + App.RELEASES_URL, "OK", null,
                                null);
                    }
                });
    }

    private void renderAbout() {
        addRow("Versão", App.VERSION_NAME + " (" + App.VERSION_CODE + ")", null, null);
        addRow("Player", "ExoPlayer (Media3)", "Reprodutor nativo do aplicativo", null);
        addRow("Repositório", "Abrir", App.RELEASES_URL, new View.OnClickListener() {
            public void onClick(View v) {
                UpdateChecker.open(home, App.RELEASES_URL);
            }
        });
    }

    // ------------------------------------------------------------------ grid callbacks

    public void onClick(PosterItem item) {
    }

    public void onLongClick(PosterItem item) {
    }
}
