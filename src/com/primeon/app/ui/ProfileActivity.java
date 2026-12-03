package com.primeon.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.primeon.app.App;
import com.primeon.app.model.Profile;
import com.primeon.app.model.ProfileStore;
import com.primeon.app.model.UserInfo;
import com.primeon.app.net.Repository;
import com.primeon.app.net.UpdateChecker;
import com.primeon.app.net.XtreamApi;

import java.util.List;

/** Profile management: one profile per Xtream code. */
public class ProfileActivity extends BaseActivity {

    public static final String EXTRA_FIRST_RUN = "first_run";

    /** Avatar tones: grays only, so the profile list stays black, white and gray. */
    private static final String[] COLORS = {"#FFFFFF", "#D0D0D0", "#A8A8A8", "#8C8C8C",
            "#6E6E6E", "#555555", "#B8B8B8", "#3A3A3A"};

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private ProfileStore store;
    private ProfileAdapter adapter;
    private ListView list;
    private EditText nameField;
    private EditText hostField;
    private EditText userField;
    private EditText passField;
    private TextView formTitle;
    private TextView statusView;
    private FrameLayout useButton;
    private FrameLayout deleteButton;
    private FrameLayout testButton;
    private Profile editing;
    private boolean firstRun;
    private String activeId = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);
        firstRun = getIntent().getBooleanExtra(EXTRA_FIRST_RUN, false);
        store = new ProfileStore(this);
        activeId = store.active() == null ? "" : store.active().id;

        LinearLayout main = Ui.column(this);
        main.addView(buildHeader(), Ui.lp(MATCH, Ui.px(46)));

        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.TOP);
        main.addView(row, Ui.lp(MATCH, 0, 1f));

        LinearLayout left = Ui.column(this);
        left.setBackgroundColor(Ui.PANEL);
        left.setPadding(Ui.px(10), Ui.px(10), Ui.px(10), Ui.px(10));
        row.addView(left, Ui.lp(Ui.px(236), MATCH));

        TextView listTitle = Ui.label(this, "PERFIS", 13, Ui.TEXT_DIM, true);
        LinearLayout.LayoutParams listTitleParams = Ui.lp(MATCH, WRAP);
        listTitleParams.bottomMargin = Ui.px(6);
        left.addView(listTitle, listTitleParams);

        adapter = new ProfileAdapter(this, new ProfileAdapter.OnClick() {
            public void onClick(int index) {
                select(index);
            }
        });
        list = new ListView(this);
        list.setAdapter(adapter);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setSelector(new android.graphics.drawable.ColorDrawable(0x00000000));
        list.setItemsCanFocus(true);
        list.setFocusable(false);
        list.setFocusableInTouchMode(false);
        list.setVerticalScrollBarEnabled(false);
        left.addView(list, Ui.lp(MATCH, 0, 1f));

        FrameLayout newButton = Ui.button(this, "NOVO PERFIL", true, new View.OnClickListener() {
            public void onClick(View v) {
                newProfile();
            }
        });
        LinearLayout.LayoutParams newParams = Ui.lp(MATCH, WRAP);
        newParams.topMargin = Ui.px(8);
        left.addView(newButton, newParams);

        FrameLayout updateButton = Ui.button(this, "VERIFICAR ATUALIZAÇÕES", false,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        checkForUpdates();
                    }
                });
        LinearLayout.LayoutParams updateParams = Ui.lp(MATCH, WRAP);
        updateParams.topMargin = Ui.px(6);
        left.addView(updateButton, updateParams);

        TextView version = Ui.label(this, "Versão " + App.VERSION_NAME + " (" + App.VERSION_CODE + ")",
                10, Ui.TEXT_FAINT, false);
        version.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams versionParams = Ui.lp(MATCH, WRAP);
        versionParams.topMargin = Ui.px(6);
        left.addView(version, versionParams);

        LinearLayout form = Ui.column(this);
        form.setPadding(Ui.px(18), Ui.px(10), Ui.px(18), Ui.px(10));
        row.addView(form, Ui.lp(0, MATCH, 1f));

        formTitle = Ui.label(this, "", 15, Ui.TEXT, true);
        LinearLayout.LayoutParams formTitleParams = Ui.lp(MATCH, WRAP);
        formTitleParams.bottomMargin = Ui.px(8);
        form.addView(formTitle, formTitleParams);

        nameField = addField(form, "Nome do perfil", "Ex.: Casa");
        hostField = addField(form, "Servidor (host:porta)", "Ex.: servidor.com:8080");
        userField = addField(form, "Usuário", "Usuário do código Xtream");
        passField = addField(form, "Senha", "Senha do código Xtream");
        passField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        LinearLayout buttons = Ui.row(this);
        LinearLayout.LayoutParams buttonsParams = Ui.lp(MATCH, WRAP);
        buttonsParams.topMargin = Ui.px(10);
        form.addView(buttons, buttonsParams);

        buttons.addView(Ui.button(this, "SALVAR", true, new View.OnClickListener() {
            public void onClick(View v) {
                save();
            }
        }), Ui.lp(WRAP, WRAP));

        testButton = Ui.button(this, "TESTAR", false, new View.OnClickListener() {
            public void onClick(View v) {
                test();
            }
        });
        LinearLayout.LayoutParams testParams = Ui.lp(WRAP, WRAP);
        testParams.leftMargin = Ui.px(6);
        buttons.addView(testButton, testParams);

        useButton = Ui.button(this, "USAR ESTE PERFIL", false, new View.OnClickListener() {
            public void onClick(View v) {
                use();
            }
        });
        LinearLayout.LayoutParams useParams = Ui.lp(WRAP, WRAP);
        useParams.leftMargin = Ui.px(6);
        buttons.addView(useButton, useParams);

        deleteButton = Ui.button(this, "EXCLUIR", false, new View.OnClickListener() {
            public void onClick(View v) {
                confirmDelete();
            }
        });
        LinearLayout.LayoutParams deleteParams = Ui.lp(WRAP, WRAP);
        deleteParams.leftMargin = Ui.px(6);
        buttons.addView(deleteButton, deleteParams);

        statusView = Ui.label(this, "", 11, Ui.TEXT_DIM, false);
        statusView.setLineSpacing(Ui.px(2), 1f);
        Ui.ellipsize(statusView, 4);
        LinearLayout.LayoutParams statusParams = Ui.lp(MATCH, WRAP);
        statusParams.topMargin = Ui.px(8);
        form.addView(statusView, statusParams);

        setupContent(main);
        refresh();
        if (firstRun || store.list().isEmpty()) {
            newProfile();
        } else {
            select(0);
        }
    }

    private View buildHeader() {
        LinearLayout header = Ui.row(this);
        header.setBackgroundColor(Ui.BG_TOP);
        header.setPadding(Ui.px(12), 0, Ui.px(12), 0);

        ImageView back = new ImageView(this);
        back.setImageDrawable(new IconDrawable(IconDrawable.BACK, android.graphics.Color.WHITE, Ui.px(2)));
        back.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        back.setPadding(Ui.px(10), Ui.px(10), Ui.px(10), Ui.px(10));
        back.setBackground(Ui.navBackground());
        back.setFocusable(true);
        back.setFocusableInTouchMode(false);
        back.setClickable(true);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finishWithResult();
            }
        });
        header.addView(back, Ui.lp(Ui.px(40), Ui.px(40)));

        TextView title = Ui.label(this, "PERFIL", 15, Ui.TEXT, true);
        LinearLayout.LayoutParams titleParams = Ui.lp(0, WRAP, 1f);
        titleParams.leftMargin = Ui.px(8);
        header.addView(title, titleParams);

        TextView hint = Ui.label(this, "Cada código Xtream é um perfil", 11, Ui.TEXT_DIM, false);
        header.addView(hint, Ui.lp(WRAP, WRAP));
        return header;
    }

    private EditText addField(LinearLayout form, String label, String hint) {
        TextView caption = Ui.label(this, label, 10, Ui.TEXT_DIM, false);
        form.addView(caption, Ui.lp(MATCH, WRAP));

        EditText field = new EditText(this);
        field.setHint(hint);
        Ui.styleInput(field);
        field.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.textSize(11));
        field.setSingleLine(true);
        field.setBackground(Ui.shape(Ui.FIELD, 4, Ui.LINE, 0.6f));
        field.setPadding(Ui.px(10), 0, Ui.px(10), 0);
        LinearLayout.LayoutParams params = Ui.lp(MATCH, Ui.px(32));
        params.bottomMargin = Ui.px(6);
        form.addView(field, params);
        return field;
    }

    private void refresh() {
        Profile active = store.active();
        activeId = active == null ? "" : active.id;
        adapter.setItems(store.list(), activeId);
        updateButtons();
    }

    private void updateButtons() {
        boolean saved = editing != null && store.get(editing.id) != null;
        useButton.setVisibility(saved ? View.VISIBLE : View.GONE);
        deleteButton.setVisibility(saved ? View.VISIBLE : View.GONE);
        formTitle.setText(saved ? "Editar perfil" : "Novo perfil");
    }

    private void select(int index) {
        List<Profile> all = store.list();
        if (index < 0 || index >= all.size()) {
            newProfile();
            return;
        }
        editing = all.get(index);
        adapter.setSelected(index);
        nameField.setText(editing.name);
        hostField.setText(editing.host);
        userField.setText(editing.username);
        passField.setText(editing.password);
        statusView.setText("");
        updateButtons();
    }

    private void newProfile() {
        editing = null;
        adapter.setSelected(-1);
        nameField.setText("");
        hostField.setText("");
        userField.setText("");
        passField.setText("");
        statusView.setText("");
        updateButtons();
        hostField.requestFocus();
    }

    /** Reads the form. Returns null (after a toast) when a required field is missing. */
    private Profile readForm() {
        String host = XtreamApi.normalizeHost(hostField.getText().toString());
        String user = userField.getText().toString().trim();
        String pass = passField.getText().toString().trim();
        String name = nameField.getText().toString().trim();
        if (host.length() == 0 || user.length() == 0) {
            toast("Preencha o servidor e o usuário");
            return null;
        }
        if (name.length() == 0) {
            name = user;
        }
        Profile p = editing != null ? editing : new Profile();
        if (editing == null) {
            p.color = COLORS[store.list().size() % COLORS.length];
            p.createdAt = System.currentTimeMillis();
        }
        p.name = name;
        p.host = host;
        p.username = user;
        p.password = pass;
        return p;
    }

    private void save() {
        Profile p = readForm();
        if (p == null) {
            return;
        }
        boolean activate = firstRun || activeId.length() == 0;
        store.save(p);
        editing = p;
        if (activate) {
            store.setActive(p.id);
        }
        firstRun = false;
        refresh();
        select(indexOf(p.id));
        toast("Perfil salvo");
        if (activate) {
            Repository.reset();
            setResult(RESULT_OK);
            finish();
        }
    }

    private int indexOf(String id) {
        List<Profile> all = store.list();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private void use() {
        if (editing == null || store.get(editing.id) == null) {
            return;
        }
        store.setActive(editing.id);
        Repository.reset();
        toast("Perfil ativo: " + editing.name);
        setResult(RESULT_OK);
        finish();
    }

    private void confirmDelete() {
        if (editing == null) {
            return;
        }
        final String id = editing.id;
        final String name = editing.name;
        showDialog("Excluir perfil", "Deseja excluir o perfil \"" + name + "\"?", "EXCLUIR",
                "CANCELAR", new View.OnClickListener() {
                    public void onClick(View v) {
                        store.delete(id);
                        editing = null;
                        refresh();
                        if (store.list().isEmpty()) {
                            newProfile();
                        } else {
                            select(0);
                        }
                    }
                });
    }

    private void test() {
        final Profile p = readForm();
        if (p == null) {
            return;
        }
        statusView.setText("Testando conexão...");
        testButton.setEnabled(false);
        new Thread(new Runnable() {
            public void run() {
                String message;
                boolean ok = false;
                try {
                    XtreamApi api = new XtreamApi(p);
                    UserInfo info = XtreamApi.parseUserInfo(api.fetch(api.actionUrl(null)));
                    StringBuilder sb = new StringBuilder();
                    sb.append(info.active() ? "Conta ativa" : "Conta ").append(info.status.length() == 0
                            ? "desconhecida" : info.status);
                    String exp = info.expDateFormatted();
                    if (exp.length() > 0) {
                        sb.append("  •  expira em ").append(exp);
                    }
                    if (info.maxConnections > 0) {
                        sb.append("  •  conexões: ").append(info.activeConnections).append("/")
                                .append(info.maxConnections);
                    }
                    message = sb.toString();
                    ok = true;
                } catch (Exception e) {
                    message = XtreamApi.describe(e);
                }
                final String text = message;
                final boolean success = ok;
                runOnUiThread(new Runnable() {
                    public void run() {
                        testButton.setEnabled(true);
                        statusView.setTextColor(success ? Ui.TEXT : Ui.TEXT_FAINT);
                        statusView.setText(text);
                    }
                });
            }
        }).start();
    }

    private void checkForUpdates() {
        toast("Verificando atualizações...");
        UpdateChecker.check(new UpdateChecker.Callback() {
            public void onResult(boolean available, String name, int code, String notes, final String url) {
                if (!available) {
                    toast("Você já está na versão mais recente (" + App.VERSION_NAME + ")");
                    return;
                }
                StringBuilder message = new StringBuilder("Nova versão ").append(name).append(" disponível.");
                if (notes != null && notes.trim().length() > 0) {
                    message.append("\n\n").append(notes.trim());
                }
                showDialog("Atualização disponível", message.toString(), "BAIXAR", "DEPOIS",
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                UpdateChecker.open(ProfileActivity.this, url);
                            }
                        });
            }

            public void onError(String message) {
                toast("Não foi possível verificar: " + message);
            }
        });
    }

    private void finishWithResult() {
        setResult(RESULT_OK);
        finish();
    }

    @Override
    protected void onBack() {
        finishWithResult();
    }
}
