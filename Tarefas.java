package app.tarefas;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.Dialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.TimePickerDialog;
import android.app.backup.BackupAgentHelper;
import android.app.backup.BackupDataInput;
import android.app.backup.BackupDataOutput;
import android.app.backup.BackupManager;
import android.app.backup.FileBackupHelper;
import android.app.backup.SharedPreferencesBackupHelper;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Tarefas {
    public static final Object DATA_LOCK = new Object();
    public static final String PREFS_NAME = "tarefas_prefs";
    public static final String DATA_FILE_NAME = "tarefas_data.json";
    public static final String CHANNEL_DUE_ID = "tarefas_due_channel";
    public static final String CHANNEL_OVERDUE_ID = "tarefas_overdue_channel";
    public static final long TRASH_RETENTION_MS = 30L * 24L * 60L * 60L * 1000L;
    public static final long OVERDUE_REMINDER_INTERVAL_MS = 10L * 60L * 1000L;
    public static final long SCHEDULED_GRACE_WINDOW_MS = 15L * 60L * 1000L;
    public static final String ACTION_NOTIFY_DUE = "app.tarefas.ACTION_NOTIFY_DUE";
    public static final String ACTION_NOTIFY_OVERDUE = "app.tarefas.ACTION_NOTIFY_OVERDUE";
    public static final String ACTION_WIDGET_OPEN_TASK = "app.tarefas.ACTION_WIDGET_OPEN_TASK";
    public static final String ACTION_WIDGET_TOGGLE_TASK = "app.tarefas.ACTION_WIDGET_TOGGLE_TASK";
    public static final String EXTRA_TASK_ID = "task_id";
    public static final String EXTRA_OCC_KEY = "occ_key";
    public static final String EXTRA_CATEGORY = "widget_category";
    public static final String EXTRA_FOCUS_COMPOSER = "focus_composer";

    private Tarefas() {}

    public static final class TarefasBackupAgent extends BackupAgentHelper {
        @Override
        public void onCreate() {
            addHelper("prefs", new SharedPreferencesBackupHelper(this, PREFS_NAME));
            addHelper("files", new FileBackupHelper(this, DATA_FILE_NAME));
        }

        @Override
        public void onBackup(ParcelFileDescriptor oldState, BackupDataOutput data, ParcelFileDescriptor newState) throws IOException {
            synchronized (DATA_LOCK) {
                super.onBackup(oldState, data, newState);
            }
        }

        @Override
        public void onRestore(BackupDataInput data, int appVersionCode, ParcelFileDescriptor newState) throws IOException {
            synchronized (DATA_LOCK) {
                super.onRestore(data, appVersionCode, newState);
            }
        }
    }

    static final class ThemeMeta {
        final String id;
        final String label;
        final boolean supportsLight;
        final boolean supportsDark;
        final int[] swatches;

        ThemeMeta(String id, String label, boolean supportsLight, boolean supportsDark, int s1, int s2, int s3) {
            this.id = id;
            this.label = label;
            this.supportsLight = supportsLight;
            this.supportsDark = supportsDark;
            this.swatches = new int[] { s1, s2, s3 };
        }
    }

    static final class ThemePalette {
        static final ThemeMeta[] THEMES = {
            new ThemeMeta("monokai_pro", "Monokai Pro", true, true, 0xFF2D2A2E, 0xFFFFD866, 0xFFFF6188),
            new ThemeMeta("nord", "Nord Theme", false, true, 0xFF2E3440, 0xFF88C0D0, 0xFFA3BE8C),
            new ThemeMeta("tokyo_night", "Tokyo Night", true, true, 0xFF1A1B26, 0xFF7AA2F7, 0xFFBB9AF7),
            new ThemeMeta("modus", "Modus", true, true, 0xFF000000, 0xFF2FAFFF, 0xFFFFFFFF),
            new ThemeMeta("everforest", "Everforest", true, true, 0xFF2D353B, 0xFFA7C080, 0xFFE69875),
            new ThemeMeta("gruvbox", "Gruvbox", true, true, 0xFF282828, 0xFFFABD2F, 0xFFFB4934),
            new ThemeMeta("srcery", "Srcery", false, true, 0xFF1C1B19, 0xFFFBB829, 0xFF0AAEB3),
            new ThemeMeta("gotham", "Gotham", false, true, 0xFF0C1014, 0xFF2AA889, 0xFF33859E),
            new ThemeMeta("sakura", "Sakura", true, false, 0xFFFEEDF3, 0xFFDF2D52, 0xFF2E916D)
        };

        static String normalizeThemeId(String id) {
            if (id != null) {
                for (ThemeMeta m : THEMES) {
                    if (m.id.equals(id)) return m.id;
                }
            }
            return "monokai_pro";
        }

        static ThemeMeta getMeta(String id) {
            String norm = normalizeThemeId(id);
            for (ThemeMeta m : THEMES) {
                if (m.id.equals(norm)) return m;
            }
            return THEMES[0];
        }

        static String resolveEffectiveMode(String mode, String themeId) {
            ThemeMeta m = getMeta(themeId);
            if (!m.supportsDark) return "light";
            if (!m.supportsLight) return "dark";
            if ("light".equals(mode) || "dark".equals(mode)) return mode;
            return "auto";
        }

        private static int withAlpha(int color, int alpha) {
            return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
        }

        final String id;
        final boolean isLight;
        final int bgChrome;
        final int bgSidebar;
        final int bgCanvas;
        final int bgSurface;
        final int bgSurfaceHover;
        final int bgSurfaceActive;
        final int bgInput;
        final int bgModal;
        final int bgToast;
        final int bgOverlay;
        final int borderSubtle;
        final int borderDefault;
        final int borderFocus;
        final int textPrimary;
        final int textSecondary;
        final int textMuted;
        final int textDim;
        final int textInverse;
        final int accentBtnBg;
        final int accentBtnFg;
        final int monoRed;
        final int monoRedSoft;
        final int monoRedBorder;
        final int monoOrange;
        final int monoOrangeSoft;
        final int monoOrangeBorder;
        final int monoYellow;
        final int monoYellowSoft;
        final int monoYellowBorder;
        final int monoGreen;
        final int monoGreenSoft;
        final int monoGreenBorder;
        final int monoCyan;
        final int monoCyanSoft;
        final int monoCyanBorder;
        final int monoPurple;
        final int monoPurpleSoft;
        final int monoPurpleBorder;
        final int bgOverdue;
        final int borderOverdue;

        private ThemePalette(
            String id, boolean isLight,
            int bgChrome, int bgSidebar, int bgCanvas, int bgSurface, int bgSurfaceHover, int bgSurfaceActive,
            int bgInput, int bgModal, int bgToast, int bgOverlay,
            int borderSubtle, int borderDefault, int borderFocus,
            int textPrimary, int textSecondary, int textMuted, int textDim, int textInverse,
            int accentBtnBg, int accentBtnFg,
            int monoRed, int monoOrange, int monoYellow, int monoGreen, int monoCyan, int monoPurple,
            int softAlpha, int borderAlpha, int overdueBgAlpha, int overdueBorderAlpha
        ) {
            this.id = id;
            this.isLight = isLight;
            this.bgChrome = bgChrome;
            this.bgSidebar = bgSidebar;
            this.bgCanvas = bgCanvas;
            this.bgSurface = bgSurface;
            this.bgSurfaceHover = bgSurfaceHover;
            this.bgSurfaceActive = bgSurfaceActive;
            this.bgInput = bgInput;
            this.bgModal = bgModal;
            this.bgToast = bgToast;
            this.bgOverlay = bgOverlay;
            this.borderSubtle = borderSubtle;
            this.borderDefault = borderDefault;
            this.borderFocus = borderFocus;
            this.textPrimary = textPrimary;
            this.textSecondary = textSecondary;
            this.textMuted = textMuted;
            this.textDim = textDim;
            this.textInverse = textInverse;
            this.accentBtnBg = accentBtnBg;
            this.accentBtnFg = accentBtnFg;
            this.monoRed = monoRed;
            this.monoRedSoft = withAlpha(monoRed, softAlpha);
            this.monoRedBorder = withAlpha(monoRed, borderAlpha);
            this.monoOrange = monoOrange;
            this.monoOrangeSoft = withAlpha(monoOrange, softAlpha);
            this.monoOrangeBorder = withAlpha(monoOrange, borderAlpha);
            this.monoYellow = monoYellow;
            this.monoYellowSoft = withAlpha(monoYellow, softAlpha);
            this.monoYellowBorder = withAlpha(monoYellow, borderAlpha);
            this.monoGreen = monoGreen;
            this.monoGreenSoft = withAlpha(monoGreen, softAlpha);
            this.monoGreenBorder = withAlpha(monoGreen, borderAlpha);
            this.monoCyan = monoCyan;
            this.monoCyanSoft = withAlpha(monoCyan, softAlpha);
            this.monoCyanBorder = withAlpha(monoCyan, borderAlpha);
            this.monoPurple = monoPurple;
            this.monoPurpleSoft = withAlpha(monoPurple, softAlpha);
            this.monoPurpleBorder = withAlpha(monoPurple, borderAlpha);
            this.bgOverdue = withAlpha(monoRed, overdueBgAlpha);
            this.borderOverdue = withAlpha(monoRed, overdueBorderAlpha);
        }

        private static ThemePalette build(String id, boolean light) {
            if ("nord".equals(id)) {
                return new ThemePalette(
                    "nord", false,
                    0xFF242933, 0xFF292E39, 0xFF2E3440, 0xFF3B4252, 0xFF434C5E, 0xFF4C566A,
                    0xFF272C36, 0xFF323846, 0xFF1E222A, 0xB814181E,
                    0x14ECEFF4, 0x24ECEFF4, 0x8C88C0D0,
                    0xFFECEFF4, 0xFFD8DEE9, 0xFF9BA5B8, 0xFF737E94, 0xFF242933,
                    0xFF88C0D0, 0xFF242933,
                    0xFFBF616A, 0xFFD08770, 0xFFEBCB8B, 0xFFA3BE8C, 0xFF88C0D0, 0xFFB48EAD,
                    0x29, 0x6B, 0x1A, 0x66
                );
            }
            if ("tokyo_night".equals(id)) {
                if (light) {
                    return new ThemePalette(
                        "tokyo_night", true,
                        0xFFD5D6DB, 0xFFDCDEE4, 0xFFE1E2E7, 0xFFECEEF2, 0xFFE5E7EC, 0xFFD9DCE3,
                        0xFFD0D2DA, 0xFFF2F3F7, 0xFF1A1B26, 0x751A1B26,
                        0x1A3760BF, 0x2E3760BF, 0x852E7DE9,
                        0xFF2B3459, 0xFF434E73, 0xFF5F6887, 0xFF7C84A1, 0xFFF2F3F7,
                        0xFF2E7DE9, 0xFFFFFFFF,
                        0xFFC64343, 0xFFB15C00, 0xFF8C6C3E, 0xFF4E751A, 0xFF007197, 0xFF7847BD,
                        0x21, 0x61, 0x14, 0x5C
                    );
                }
                return new ThemePalette(
                    "tokyo_night", false,
                    0xFF16161E, 0xFF181822, 0xFF1A1B26, 0xFF24283B, 0xFF2B3046, 0xFF343A55,
                    0xFF1F2335, 0xFF1F2335, 0xFF13141B, 0xB80A0B12,
                    0x14C0CAF5, 0x24C0CAF5, 0x8C7AA2F7,
                    0xFFC0CAF5, 0xFFA9B1D6, 0xFF7F87AA, 0xFF565F89, 0xFF16161E,
                    0xFF7AA2F7, 0xFF16161E,
                    0xFFF7768E, 0xFFFF9E64, 0xFFE0AF68, 0xFF9ECE6A, 0xFF7DCFFF, 0xFFBB9AF7,
                    0x26, 0x61, 0x17, 0x61
                );
            }
            if ("modus".equals(id)) {
                if (light) {
                    return new ThemePalette(
                        "modus", true,
                        0xFFEFEFEF, 0xFFF2F2F2, 0xFFFFFFFF, 0xFFF7F7F7, 0xFFEDEDED, 0xFFE0E0E0,
                        0xFFEAEAEA, 0xFFFFFFFF, 0xFF181818, 0x80000000,
                        0x24000000, 0x3D000000, 0xA60031A9,
                        0xFF000000, 0xFF282828, 0xFF595959, 0xFF767676, 0xFFFFFFFF,
                        0xFF0031A9, 0xFFFFFFFF,
                        0xFFA60000, 0xFF884900, 0xFF6F5500, 0xFF006800, 0xFF005E8B, 0xFF531AB6,
                        0x1C, 0x66, 0x14, 0x6B
                    );
                }
                return new ThemePalette(
                    "modus", false,
                    0xFF0D0E1C, 0xFF111111, 0xFF000000, 0xFF1E1E1E, 0xFF2A2A2A, 0xFF363636,
                    0xFF171717, 0xFF141414, 0xFF262626, 0xC7000000,
                    0x24FFFFFF, 0x3DFFFFFF, 0xB32FAFFF,
                    0xFFFFFFFF, 0xFFD4D4D4, 0xFF989898, 0xFF737373, 0xFF000000,
                    0xFF2FAFFF, 0xFF000000,
                    0xFFFF5F59, 0xFFFEC43F, 0xFFD0BC00, 0xFF44BC44, 0xFF00D3D0, 0xFFB6A0FF,
                    0x29, 0x70, 0x1A, 0x6E
                );
            }
            if ("everforest".equals(id)) {
                if (light) {
                    return new ThemePalette(
                        "everforest", true,
                        0xFFEFEBD4, 0xFFF4F0D9, 0xFFFDF6E3, 0xFFFFFBF0, 0xFFF4F0D9, 0xFFE6E2CC,
                        0xFFECE7D0, 0xFFFFFDF5, 0xFF343F44, 0x73343F44,
                        0x1F5C6A72, 0x335C6A72, 0x8C5A7532,
                        0xFF3D484D, 0xFF5C6A72, 0xFF708089, 0xFF8D9B93, 0xFFFDF6E3,
                        0xFF5A7532, 0xFFFDF6E3,
                        0xFFD4474A, 0xFFCC6329, 0xFFA67E00, 0xFF5A7532, 0xFF2E8B6E, 0xFFAD4F82,
                        0x1F, 0x61, 0x14, 0x5E
                    );
                }
                return new ThemePalette(
                    "everforest", false,
                    0xFF232A2E, 0xFF282F34, 0xFF2D353B, 0xFF343F44, 0xFF3D484D, 0xFF475258,
                    0xFF272E33, 0xFF2F383E, 0xFF1E2326, 0xB8161B1E,
                    0x17D3C6AA, 0x29D3C6AA, 0x8CA7C080,
                    0xFFD3C6AA, 0xFFBDC3AF, 0xFF9DA9A0, 0xFF7A8478, 0xFF232A2E,
                    0xFFA7C080, 0xFF232A2E,
                    0xFFE67E80, 0xFFE69875, 0xFFDBBC7F, 0xFFA7C080, 0xFF83C092, 0xFFD699B6,
                    0x26, 0x61, 0x17, 0x61
                );
            }
            if ("gruvbox".equals(id)) {
                if (light) {
                    return new ThemePalette(
                        "gruvbox", true,
                        0xFFEBDBB2, 0xFFF2E5BC, 0xFFFBF1C7, 0xFFFFF9E6, 0xFFF2E5BC, 0xFFE5D5A8,
                        0xFFEBDBB2, 0xFFFFFBF0, 0xFF282828, 0x75282828,
                        0x1F3C3836, 0x333C3836, 0x8CB57614,
                        0xFF282828, 0xFF504945, 0xFF665C54, 0xFF7C6F64, 0xFFFBF1C7,
                        0xFF3C3836, 0xFFFABD2F,
                        0xFF9D0006, 0xFFAF3A03, 0xFFB57614, 0xFF79740E, 0xFF076678, 0xFF8F3F71,
                        0x1F, 0x61, 0x14, 0x5E
                    );
                }
                return new ThemePalette(
                    "gruvbox", false,
                    0xFF1D2021, 0xFF222222, 0xFF282828, 0xFF32302F, 0xFF3C3836, 0xFF504945,
                    0xFF21201E, 0xFF2C2A29, 0xFF181A1B, 0xB8121210,
                    0x17EBDBB2, 0x26EBDBB2, 0x8CFABD2F,
                    0xFFEBDBB2, 0xFFD5C4A1, 0xFFA89984, 0xFF7C6F64, 0xFF1D2021,
                    0xFFFABD2F, 0xFF1D2021,
                    0xFFFB4934, 0xFFFE8019, 0xFFFABD2F, 0xFFB8BB26, 0xFF83A598, 0xFFD3869B,
                    0x26, 0x61, 0x17, 0x61
                );
            }
            if ("srcery".equals(id)) {
                return new ThemePalette(
                    "srcery", false,
                    0xFF141311, 0xFF181715, 0xFF1C1B19, 0xFF262522, 0xFF2D2C29, 0xFF3A3834,
                    0xFF171614, 0xFF22211E, 0xFF100F0E, 0xC20C0B0A,
                    0x17FCE8C3, 0x29FCE8C3, 0x8CFBB829,
                    0xFFFCE8C3, 0xFFD4C3A3, 0xFF918175, 0xFF6C6057, 0xFF1C1B19,
                    0xFFFBB829, 0xFF1C1B19,
                    0xFFEF2F27, 0xFFFF5F00, 0xFFFBB829, 0xFF519F50, 0xFF0AAEB3, 0xFFE02C6D,
                    0x26, 0x66, 0x1A, 0x66
                );
            }
            if ("gotham".equals(id)) {
                return new ThemePalette(
                    "gotham", false,
                    0xFF090D10, 0xFF0A0F14, 0xFF0C1014, 0xFF11151C, 0xFF172129, 0xFF1E2C36,
                    0xFF0A0E12, 0xFF10151B, 0xFF070A0D, 0xC704070A,
                    0x1799D1CE, 0x2999D1CE, 0x942AA889,
                    0xFF99D1CE, 0xFF7FAEB0, 0xFF599CAB, 0xFF3D6B75, 0xFF0A0F14,
                    0xFF2AA889, 0xFF0A0F14,
                    0xFFC23127, 0xFFD26937, 0xFFEDB443, 0xFF2AA889, 0xFF33859E, 0xFF888CA6,
                    0x29, 0x6B, 0x1C, 0x6B
                );
            }
            if ("sakura".equals(id)) {
                return new ThemePalette(
                    "sakura", true,
                    0xFFF8E2E7, 0xFFFBE8EE, 0xFFFEEDF3, 0xFFFFF8FA, 0xFFFBE8EE, 0xFFF2D3DB,
                    0xFFF6DCE3, 0xFFFFF9FB, 0xFF423337, 0x6B423337,
                    0x1C564448, 0x33564448, 0x80DF2D52,
                    0xFF423337, 0xFF564448, 0xFF755F64, 0xFF967D83, 0xFFFFF8FA,
                    0xFFDF2D52, 0xFFFFFFFF,
                    0xFFDF2D52, 0xFFD95414, 0xFF9E7037, 0xFF2E916D, 0xFF1D8991, 0xFF5E2180,
                    0x1F, 0x5E, 0x14, 0x5E
                );
            }
            if (light) {
                return new ThemePalette(
                    "monokai_pro", true,
                    0xFFEEEBE5, 0xFFF3F0EA, 0xFFFAF8F4, 0xFFFFFFFF, 0xFFF5F2EC, 0xFFEAE5DC,
                    0xFFEDEAE3, 0xFFFFFFFF, 0xFF221F22, 0x7A161417,
                    0x14221F22, 0x24221F22, 0x8C9A6F00,
                    0xFF221F22, 0xFF4C494D, 0xFF69656A, 0xFF868288, 0xFFFCFCFA,
                    0xFF2D2A2E, 0xFFFFD866,
                    0xFFCF2F59, 0xFFC4581F, 0xFF9A6F00, 0xFF3F7D19, 0xFF0B7A8C, 0xFF624AC2,
                    0x1F, 0x5E, 0x12, 0x57
                );
            }
            return new ThemePalette(
                "monokai_pro", false,
                0xFF1E1C1F, 0xFF221F22, 0xFF2D2A2E, 0xFF343136, 0xFF3B383D, 0xFF423F45,
                0xFF272428, 0xFF2A272B, 0xFF1D1B1E, 0xAD121013,
                0x14FCFCFA, 0x21FCFCFA, 0x80FFD866,
                0xFFFCFCFA, 0xFFC9C7C6, 0xFF9A9899, 0xFF727072, 0xFF1E1C1F,
                0xFFFFD866, 0xFF1E1C1F,
                0xFFFF6188, 0xFFFC9867, 0xFFFFD866, 0xFFA9DC76, 0xFF78DCE8, 0xFFAB9DF2,
                0x24, 0x59, 0x14, 0x5C
            );
        }

        static ThemePalette resolve(Context ctx, String mode) {
            return resolve(ctx, mode, "monokai_pro");
        }

        static ThemePalette resolve(Context ctx, String mode, String themeId) {
            String normId = normalizeThemeId(themeId);
            String effMode = resolveEffectiveMode(mode, normId);
            boolean light;
            if ("light".equals(effMode)) {
                light = true;
            } else if ("dark".equals(effMode)) {
                light = false;
            } else {
                int uiMode = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
                light = uiMode != Configuration.UI_MODE_NIGHT_YES;
            }
            return build(normId, light);
        }

        int priorityColor(String priority) {
            if ("high".equals(priority)) return monoRed;
            if ("medium".equals(priority)) return monoOrange;
            return monoGreen;
        }

        int prioritySoft(String priority) {
            if ("high".equals(priority)) return monoRedSoft;
            if ("medium".equals(priority)) return monoOrangeSoft;
            return monoGreenSoft;
        }

        int priorityBorder(String priority) {
            if ("high".equals(priority)) return monoRedBorder;
            if ("medium".equals(priority)) return monoOrangeBorder;
            return monoGreenBorder;
        }
    }

    static final class RecurrenceSpec {
        String type = "";
        int interval = 1;
        Integer weekday = null;
        Integer dayOfMonth = null;
        Integer month = null;
        List<Integer> days = null;
        String anchor = null;
        boolean excludeHolidays = false;
        List<Integer> excludedWeekdays = null;
        List<String> excludedDates = null;
        String holidayKey = null;

        RecurrenceSpec copy() {
            RecurrenceSpec r = new RecurrenceSpec();
            r.type = type;
            r.interval = interval;
            r.weekday = weekday;
            r.dayOfMonth = dayOfMonth;
            r.month = month;
            r.days = days != null ? new ArrayList<>(days) : null;
            r.anchor = anchor;
            r.excludeHolidays = excludeHolidays;
            r.excludedWeekdays = excludedWeekdays != null ? new ArrayList<>(excludedWeekdays) : null;
            r.excludedDates = excludedDates != null ? new ArrayList<>(excludedDates) : null;
            r.holidayKey = holidayKey;
            return r;
        }

        boolean hasExceptions() {
            return excludeHolidays
                || (excludedWeekdays != null && !excludedWeekdays.isEmpty())
                || (excludedDates != null && !excludedDates.isEmpty());
        }

        JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("type", type);
            if (interval > 1 || type.startsWith("every_n_")) obj.put("interval", interval);
            if (weekday != null) obj.put("weekday", weekday);
            if (dayOfMonth != null) obj.put("dayOfMonth", dayOfMonth);
            if (month != null) obj.put("month", month);
            if (days != null) {
                JSONArray arr = new JSONArray();
                for (Integer d : days) arr.put(d);
                obj.put("days", arr);
            }
            if (anchor != null && !anchor.isEmpty()) obj.put("anchor", anchor);
            if (excludeHolidays) obj.put("excludeHolidays", true);
            if (excludedWeekdays != null && !excludedWeekdays.isEmpty()) {
                JSONArray arr = new JSONArray();
                for (Integer d : excludedWeekdays) arr.put(d);
                obj.put("excludedWeekdays", arr);
            }
            if (excludedDates != null && !excludedDates.isEmpty()) {
                JSONArray arr = new JSONArray();
                for (String ds : excludedDates) arr.put(ds);
                obj.put("excludedDates", arr);
            }
            if (holidayKey != null && !holidayKey.isEmpty()) obj.put("holidayKey", holidayKey);
            return obj;
        }

        static RecurrenceSpec fromJson(JSONObject obj) {
            if (obj == null) return null;
            String t = obj.optString("type", "").trim();
            if (t.isEmpty()) return null;
            RecurrenceSpec r = new RecurrenceSpec();
            r.type = t;
            r.interval = Math.max(1, obj.optInt("interval", 1));
            if (obj.has("weekday") && !obj.isNull("weekday")) r.weekday = obj.optInt("weekday");
            if (obj.has("dayOfMonth") && !obj.isNull("dayOfMonth")) r.dayOfMonth = obj.optInt("dayOfMonth");
            if (obj.has("month") && !obj.isNull("month")) r.month = obj.optInt("month");
            if (obj.has("days") && !obj.isNull("days")) {
                JSONArray arr = obj.optJSONArray("days");
                if (arr != null && arr.length() > 0) {
                    r.days = new ArrayList<>();
                    for (int i = 0; i < arr.length(); i++) {
                        int d = arr.optInt(i, -1);
                        if (d >= 0 && d <= 6 && !r.days.contains(d)) r.days.add(d);
                    }
                    Collections.sort(r.days);
                }
            }
            String anc = obj.optString("anchor", "");
            r.anchor = anc.isEmpty() ? null : anc;
            r.excludeHolidays = obj.optBoolean("excludeHolidays", false);
            if (obj.has("excludedWeekdays") && !obj.isNull("excludedWeekdays")) {
                JSONArray arr = obj.optJSONArray("excludedWeekdays");
                if (arr != null && arr.length() > 0) {
                    r.excludedWeekdays = new ArrayList<>();
                    for (int i = 0; i < arr.length(); i++) {
                        int d = arr.optInt(i, -1);
                        if (d >= 0 && d <= 6 && !r.excludedWeekdays.contains(d)) r.excludedWeekdays.add(d);
                    }
                    Collections.sort(r.excludedWeekdays);
                }
            }
            if (obj.has("excludedDates") && !obj.isNull("excludedDates")) {
                JSONArray arr = obj.optJSONArray("excludedDates");
                if (arr != null && arr.length() > 0) {
                    r.excludedDates = new ArrayList<>();
                    for (int i = 0; i < arr.length(); i++) {
                        String ds = arr.optString(i, "").trim();
                        if (ds.matches("\\d{4}-\\d{2}-\\d{2}") && !r.excludedDates.contains(ds)) r.excludedDates.add(ds);
                    }
                    Collections.sort(r.excludedDates);
                }
            }
            String hk = obj.optString("holidayKey", "");
            r.holidayKey = hk.isEmpty() ? null : hk;
            return r;
        }
    }

    static final class StepItem {
        String id;
        String title;
        boolean completed;

        StepItem(String id, String title, boolean completed) {
            this.id = id;
            this.title = title;
            this.completed = completed;
        }

        StepItem copy() {
            return new StepItem(id, title, completed);
        }

        JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("id", id);
            obj.put("title", title);
            obj.put("completed", completed);
            return obj;
        }
    }

    static final class TagItem {
        String id;
        String name;
        long createdAt;

        TagItem(String id, String name, long createdAt) {
            this.id = id;
            this.name = name;
            this.createdAt = createdAt;
        }

        JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("id", id);
            obj.put("name", name);
            obj.put("createdAt", createdAt);
            return obj;
        }
    }

    static final class TaskItem {
        String id;
        String title;
        String details = "";
        String dueDate;
        String dueTime;
        String priority = "low";
        List<String> tags = new ArrayList<>();
        List<StepItem> steps = new ArrayList<>();
        RecurrenceSpec recurrence;
        boolean isDraft = false;
        boolean completed = false;
        Long completedAt = null;
        long createdAt;
        long updatedAt;
        Long deletedAt = null;
        String originalDueDate = null;
        int overdueCount = 0;
        boolean isProjectedOccurrence = false;

        TaskItem copy() {
            TaskItem t = new TaskItem();
            t.id = id;
            t.title = title;
            t.details = details;
            t.dueDate = dueDate;
            t.dueTime = dueTime;
            t.priority = priority;
            t.tags = new ArrayList<>(tags);
            t.steps = new ArrayList<>();
            for (StepItem s : steps) t.steps.add(s.copy());
            t.recurrence = recurrence != null ? recurrence.copy() : null;
            t.isDraft = isDraft;
            t.completed = completed;
            t.completedAt = completedAt;
            t.createdAt = createdAt;
            t.updatedAt = updatedAt;
            t.deletedAt = deletedAt;
            t.originalDueDate = originalDueDate;
            t.overdueCount = overdueCount;
            t.isProjectedOccurrence = isProjectedOccurrence;
            return t;
        }

        JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("id", id);
            obj.put("title", title);
            obj.put("details", details != null ? details : "");
            obj.put("dueDate", dueDate != null ? dueDate : JSONObject.NULL);
            obj.put("dueTime", dueTime != null ? dueTime : JSONObject.NULL);
            obj.put("priority", priority);
            JSONArray tagArr = new JSONArray();
            for (String tid : tags) tagArr.put(tid);
            obj.put("tags", tagArr);
            JSONArray stepArr = new JSONArray();
            for (StepItem s : steps) stepArr.put(s.toJson());
            obj.put("steps", stepArr);
            obj.put("recurrence", recurrence != null ? recurrence.toJson() : JSONObject.NULL);
            obj.put("isDraft", isDraft);
            obj.put("completed", completed);
            obj.put("completedAt", completedAt != null ? completedAt : JSONObject.NULL);
            obj.put("createdAt", createdAt);
            obj.put("updatedAt", updatedAt);
            obj.put("deletedAt", deletedAt != null ? deletedAt : JSONObject.NULL);
            obj.put("originalDueDate", originalDueDate != null ? originalDueDate : JSONObject.NULL);
            obj.put("overdueCount", overdueCount);
            return obj;
        }
    }

    static String uid(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    static String normalizeText(String str) {
        if (str == null) return "";
        String nfd = Normalizer.normalize(str.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return nfd.replaceAll("[\\u0300-\\u036f]", "").trim();
    }

    static final class DateUtils {
        static final String[] WEEKDAY_NAMES_SHORT = {"Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"};
        static final String[] WEEKDAY_NAMES_FULL = {
            "domingo", "segunda-feira", "terça-feira", "quarta-feira", "quinta-feira", "sexta-feira", "sábado"
        };
        static final String[] WEEKDAY_NAMES_PLURAL = {
            "domingos", "segundas", "terças", "quartas", "quintas", "sextas", "sábados"
        };
        static final String[] MONTH_NAMES_FULL = {
            "janeiro", "fevereiro", "março", "abril", "maio", "junho",
            "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"
        };
        static final String[] MONTH_NAMES_CAP = {
            "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
            "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"
        };
        static final String[] MONTH_NAMES_SHORT = {
            "jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez"
        };
        static final LinkedHashMap<String, String> RECURRENCE_LABELS = new LinkedHashMap<>();
        static {
            RECURRENCE_LABELS.put("daily", "Diária");
            RECURRENCE_LABELS.put("weekdays", "Dias úteis");
            RECURRENCE_LABELS.put("weekends", "Fins de semana");
            RECURRENCE_LABELS.put("weekly", "Semanal");
            RECURRENCE_LABELS.put("monthly", "Mensal");
            RECURRENCE_LABELS.put("yearly", "Anual");
        }

        static String pad2(int n) {
            return n < 10 ? "0" + n : String.valueOf(n);
        }

        static String toDateStr(Calendar cal) {
            return cal.get(Calendar.YEAR) + "-" + pad2(cal.get(Calendar.MONTH) + 1) + "-" + pad2(cal.get(Calendar.DAY_OF_MONTH));
        }

        static String todayStr() {
            return toDateStr(Calendar.getInstance());
        }

        static String currentTimeStr() {
            Calendar cal = Calendar.getInstance();
            return pad2(cal.get(Calendar.HOUR_OF_DAY)) + ":" + pad2(cal.get(Calendar.MINUTE));
        }

        static Calendar parseDateCal(String dateStr) {
            if (dateStr == null || !dateStr.matches("\\d{4}-\\d{2}-\\d{2}")) return null;
            int y = Integer.parseInt(dateStr.substring(0, 4));
            int m = Integer.parseInt(dateStr.substring(5, 7)) - 1;
            int d = Integer.parseInt(dateStr.substring(8, 10));
            Calendar cal = Calendar.getInstance();
            cal.setLenient(false);
            try {
                cal.set(y, m, d, 0, 0, 0);
                cal.set(Calendar.MILLISECOND, 0);
                cal.getTime();
                return cal;
            } catch (Exception e) {
                return null;
            }
        }

        static String addDays(String dateStr, int days) {
            Calendar cal = parseDateCal(dateStr);
            if (cal == null) cal = Calendar.getInstance();
            cal.add(Calendar.DAY_OF_MONTH, days);
            return toDateStr(cal);
        }

        static String addMonths(String dateStr, int months) {
            Calendar cal = parseDateCal(dateStr);
            if (cal == null) cal = Calendar.getInstance();
            int origDay = cal.get(Calendar.DAY_OF_MONTH);
            cal.set(Calendar.DAY_OF_MONTH, 1);
            cal.add(Calendar.MONTH, months);
            int maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
            cal.set(Calendar.DAY_OF_MONTH, Math.min(origDay, maxDay));
            return toDateStr(cal);
        }

        static String addYears(String dateStr, int years) {
            Calendar cal = parseDateCal(dateStr);
            if (cal == null) cal = Calendar.getInstance();
            int origMonth = cal.get(Calendar.MONTH);
            int origDay = cal.get(Calendar.DAY_OF_MONTH);
            cal.set(Calendar.DAY_OF_MONTH, 1);
            cal.set(Calendar.YEAR, cal.get(Calendar.YEAR) + years);
            cal.set(Calendar.MONTH, origMonth);
            int maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
            cal.set(Calendar.DAY_OF_MONTH, Math.min(origDay, maxDay));
            return toDateStr(cal);
        }

        static int getDow(Calendar cal) {
            return cal.get(Calendar.DAY_OF_WEEK) - 1; // 0=Dom..6=Sab
        }

        static int getDow(String dateStr) {
            Calendar cal = parseDateCal(dateStr);
            return cal != null ? getDow(cal) : 0;
        }

        static long daysBetween(String startDateStr, String endDateStr) {
            Calendar a = parseDateCal(startDateStr);
            Calendar b = parseDateCal(endDateStr);
            if (a == null || b == null) return 0;
            a.set(Calendar.HOUR_OF_DAY, 12);
            b.set(Calendar.HOUR_OF_DAY, 12);
            long diffMs = b.getTimeInMillis() - a.getTimeInMillis();
            return Math.round(diffMs / (24.0 * 60.0 * 60.0 * 1000.0));
        }

        private static String matchTitleCase(String orig, String rep) {
            if (orig == null || orig.isEmpty() || rep == null || rep.isEmpty()) return rep;
            char ch = orig.charAt(0);
            if (Character.isUpperCase(ch)) {
                return Character.toUpperCase(rep.charAt(0)) + rep.substring(1);
            }
            return rep;
        }

        private static String normRelPrefix(String rawPref) {
            if (rawPref == null) return "em ";
            String low = rawPref.toLowerCase(Locale.ROOT);
            if (low.matches("^daqui\\s+(?:a|ha|h[áa])\\s+$")) return "daqui a ";
            if (low.matches("^daqui\\s+em\\s+$")) return "daqui em ";
            if (low.matches("^daqui\\s+$")) return "daqui ";
            if (low.matches("^dentro\\s+de\\s+$")) return "dentro de ";
            if (low.matches("^dentre\\s+$")) return "dentre ";
            return "em ";
        }

        private static final String DYN_NUM_WORD_RE = "(?:\\d{1,3}|um|uma|dois|duas|tr[eê]s|quatro|cinco|seis|sete|oito|nove|dez|onze|doze|quinze|vinte|trinta|meia)";
        private static final String DYN_TIME_UNIT_RE = "(?:minutos?|mins?|horas?|hrs?|h)";
        private static final String DYN_DAY_UNIT_RE = "(?:dias?|semanas?|sems?|quinzenas?|m[eê]s|meses|anos?)";
        private static final String DYN_PREF_RE = "(?:daqui\\s+(?:a|em|ha|h[áa])\\s+|daqui\\s+|dentro\\s+de\\s+|dentre\\s+|em\\s+|ap[oó]s\\s+)";
        private static final Pattern DYN_PREF_START_PAT = Pattern.compile("^" + DYN_PREF_RE, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        private static final Pattern DYN_DE_NUM_PAT = Pattern.compile("de\\s+" + DYN_NUM_WORD_RE + "\\s+$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        private static final Pattern DYN_TODO_PAT = Pattern.compile("(?:todo|toda|todos\\s+os|todas\\s+as)\\s+$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        private static final Pattern DYN_TOKEN_PAT = Pattern.compile(
            "(" + DYN_PREF_RE + "(?:(?:uma|1)\\s+hora\\s+e\\s+meia|meia\\s+hora))"
            + "|(" + DYN_PREF_RE + ")(" + DYN_NUM_WORD_RE + ")\\s*(" + DYN_TIME_UNIT_RE + ")"
            + "|(" + DYN_PREF_RE + ")(" + DYN_NUM_WORD_RE + ")\\s+(" + DYN_DAY_UNIT_RE + ")"
            + "|(depois\\s+de\\s+amanh[ãa]|amanh[ãa]|hoje|ontem)"
            + "|(daqui\\s+a\\s+pouco|logo\\s+mais)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
        );

        static String formatDynamicTitle(TaskItem task, Calendar now) {
            if (task == null || task.title == null) return "";
            String title = task.title;
            if (title.isEmpty() || task.completed || task.dueDate == null || !task.dueDate.matches("\\d{4}-\\d{2}-\\d{2}")) {
                return title;
            }
            if (now == null) now = Calendar.getInstance();
            String todayS = toDateStr(now);
            long diffDays = daysBetween(todayS, task.dueDate);
            boolean hasTime = task.dueTime != null && task.dueTime.matches("\\d{2}:\\d{2}");
            Long deltaMs = null;
            if (hasTime) {
                Calendar target = parseDateCal(task.dueDate);
                if (target != null) {
                    target.set(Calendar.HOUR_OF_DAY, Integer.parseInt(task.dueTime.substring(0, 2)));
                    target.set(Calendar.MINUTE, Integer.parseInt(task.dueTime.substring(3, 5)));
                    target.set(Calendar.SECOND, 0);
                    target.set(Calendar.MILLISECOND, 0);
                    deltaMs = target.getTimeInMillis() - now.getTimeInMillis();
                } else {
                    hasTime = false;
                }
            }

            Matcher m = DYN_TOKEN_PAT.matcher(title);
            StringBuilder out = new StringBuilder(title.length() + 16);
            int lastEnd = 0;
            while (m.find()) {
                int start = m.start();
                int end = m.end();
                String full = m.group(0);
                boolean prevWord = start > 0 && (Character.isLetterOrDigit(title.charAt(start - 1)) || title.charAt(start - 1) == '_');
                boolean nextWord = end < title.length() && (Character.isLetterOrDigit(title.charAt(end)) || title.charAt(end) == '_');
                if (prevWord || nextWord) continue;

                String before = title.substring(Math.max(0, start - 18), start).toLowerCase(Locale.ROOT);
                String gHalf = m.group(1);
                String gTimePref = m.group(2);
                String gTimeUnit = m.group(4);
                String gDayPref = m.group(5);
                String gDayUnit = m.group(7);
                String gKw = m.group(8);
                String gSoon = m.group(9);

                if (full.toLowerCase(Locale.ROOT).startsWith("em ") && DYN_DE_NUM_PAT.matcher(before).find()) continue;
                if ((gKw != null || gSoon != null) && DYN_TODO_PAT.matcher(before).find()) continue;

                String rep = null;
                if (gHalf != null || gTimePref != null) {
                    if (!hasTime || deltaMs == null) continue;
                    String rawPref;
                    if (gHalf != null) {
                        Matcher pm = DYN_PREF_START_PAT.matcher(gHalf);
                        rawPref = pm.find() ? pm.group(0) : "em ";
                    } else {
                        rawPref = gTimePref;
                    }
                    String pref = normRelPrefix(rawPref);
                    String unitLow = gTimeUnit != null ? gTimeUnit.toLowerCase(Locale.ROOT) : "";
                    boolean isShort = unitLow.equals("h") || unitLow.equals("hr") || unitLow.equals("hrs") || unitLow.equals("min") || unitLow.equals("mins");
                    boolean isHourUnit = gHalf != null || unitLow.startsWith("h");
                    if (deltaMs > -60_000L && deltaMs <= 0L) {
                        rep = "agora";
                    } else if (deltaMs > 0L) {
                        long remMin = (long) Math.ceil(deltaMs / 60_000.0);
                        if (remMin >= 1440L) {
                            rep = (diffDays == 1L) ? "amanhã" : (pref + diffDays + " dias");
                        } else if (remMin >= 60L) {
                            long remH = (long) Math.ceil(remMin / 60.0);
                            rep = (isShort && isHourUnit)
                                ? (pref + remH + "h")
                                : (pref + remH + (remH == 1L ? " hora" : " horas"));
                        } else {
                            rep = isShort
                                ? (pref + remMin + " min")
                                : (pref + remMin + (remMin == 1L ? " minuto" : " minutos"));
                        }
                    } else {
                        long pastMin = (-deltaMs) / 60_000L;
                        if (pastMin < 60L) {
                            rep = isShort
                                ? ("há " + pastMin + " min")
                                : ("há " + pastMin + (pastMin == 1L ? " minuto" : " minutos"));
                        } else if (pastMin < 1440L) {
                            long pastH = pastMin / 60L;
                            rep = (isShort && isHourUnit)
                                ? ("há " + pastH + "h")
                                : ("há " + pastH + (pastH == 1L ? " hora" : " horas"));
                        } else if (diffDays == -1L) {
                            rep = "ontem";
                        } else {
                            rep = "há " + (-diffDays) + " dias";
                        }
                    }
                    rep = matchTitleCase(full, rep);
                } else if (gDayPref != null) {
                    String pref = normRelPrefix(gDayPref);
                    String uLow = normalizeText(gDayUnit);
                    if (diffDays == 0L) rep = "hoje";
                    else if (diffDays == 1L) rep = "amanhã";
                    else if (diffDays == -1L) rep = "ontem";
                    else if (diffDays < -1L) rep = "há " + (-diffDays) + " dias";
                    else if ((uLow.startsWith("semana") || uLow.startsWith("sem")) && diffDays >= 7L && diffDays % 7L == 0L) {
                        long w = diffDays / 7L;
                        rep = pref + w + (w == 1L ? " semana" : " semanas");
                    } else if (uLow.startsWith("quinzena") && diffDays >= 15L && diffDays % 15L == 0L) {
                        long q = diffDays / 15L;
                        rep = pref + q + (q == 1L ? " quinzena" : " quinzenas");
                    } else if (uLow.startsWith("mes") && diffDays >= 30L) {
                        long mo = Math.round(diffDays / 30.0);
                        rep = pref + mo + (mo == 1L ? " mês" : " meses");
                    } else if (uLow.startsWith("ano") && diffDays >= 365L) {
                        long yr = Math.round(diffDays / 365.0);
                        rep = pref + yr + (yr == 1L ? " ano" : " anos");
                    } else {
                        rep = pref + diffDays + " dias";
                    }
                    rep = matchTitleCase(full, rep);
                } else if (gKw != null) {
                    if (diffDays == 0L) rep = "hoje";
                    else if (diffDays == 1L) rep = "amanhã";
                    else if (diffDays == 2L) rep = "depois de amanhã";
                    else if (diffDays == -1L) rep = "ontem";
                    else if (diffDays > 2L) rep = "em " + diffDays + " dias";
                    else rep = "há " + (-diffDays) + " dias";
                    rep = matchTitleCase(full, rep);
                } else if (gSoon != null && hasTime && deltaMs != null) {
                    if (deltaMs > -60_000L && deltaMs <= 0L) rep = matchTitleCase(full, "agora");
                    else if (deltaMs <= -60_000L) {
                        long pastMin = (-deltaMs) / 60_000L;
                        if (pastMin < 60L) rep = matchTitleCase(full, "há " + pastMin + " min");
                        else if (pastMin < 1440L) rep = matchTitleCase(full, "há " + (pastMin / 60L) + "h");
                        else if (diffDays == -1L) rep = matchTitleCase(full, "ontem");
                        else rep = matchTitleCase(full, "há " + (-diffDays) + " dias");
                    }
                }

                if (rep != null) {
                    out.append(title, lastEnd, start);
                    out.append(rep);
                    lastEnd = end;
                }
            }
            if (lastEnd == 0) return title;
            out.append(title, lastEnd, title.length());
            return out.toString();
        }

        static int daysInMonth(int year, int month0) {
            Calendar c = Calendar.getInstance();
            c.set(year, month0, 1, 0, 0, 0);
            return c.getActualMaximum(Calendar.DAY_OF_MONTH);
        }

        static String nextRecurringWeekdayDate(int weekday, Calendar now) {
            int current = getDow(now);
            int diff = (weekday - current + 7) % 7;
            Calendar copy = (Calendar) now.clone();
            copy.add(Calendar.DAY_OF_MONTH, diff);
            return toDateStr(copy);
        }

        static String nextCustomWeekdayDate(List<Integer> days, Calendar now) {
            if (days == null || days.isEmpty()) return todayStr();
            for (int offset = 0; offset < 7; offset++) {
                Calendar d = (Calendar) now.clone();
                d.add(Calendar.DAY_OF_MONTH, offset);
                if (days.contains(getDow(d))) return toDateStr(d);
            }
            return todayStr();
        }

        static String nextWeekendDate(Calendar now) {
            int current = getDow(now);
            if (current == 0 || current == 6) return toDateStr(now);
            Calendar copy = (Calendar) now.clone();
            copy.add(Calendar.DAY_OF_MONTH, 6 - current);
            return toDateStr(copy);
        }

        static String nextMonthlyDayDate(int dayOfMonth, Calendar now) {
            int year = now.get(Calendar.YEAR);
            int month = now.get(Calendar.MONTH);
            int todayDay = now.get(Calendar.DAY_OF_MONTH);
            int maxCur = daysInMonth(year, month);
            int targetCur = Math.min(dayOfMonth, maxCur);
            Calendar cand = Calendar.getInstance();
            if (targetCur >= todayDay) {
                cand.set(year, month, targetCur, 0, 0, 0);
            } else {
                int ny = month == 11 ? year + 1 : year;
                int nm = (month + 1) % 12;
                int maxNext = daysInMonth(ny, nm);
                cand.set(ny, nm, Math.min(dayOfMonth, maxNext), 0, 0, 0);
            }
            return toDateStr(cand);
        }

        static String nextMonthEndDate(Calendar now, int monthOffset) {
            Calendar c = Calendar.getInstance();
            c.set(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + monthOffset, 1, 0, 0, 0);
            c.set(Calendar.DAY_OF_MONTH, c.getActualMaximum(Calendar.DAY_OF_MONTH));
            return toDateStr(c);
        }

        static String nextYearlyDate(int month0, int dayOfMonth, Calendar now) {
            int year = now.get(Calendar.YEAR);
            int maxCur = daysInMonth(year, month0);
            Calendar cand = Calendar.getInstance();
            cand.set(year, month0, Math.min(dayOfMonth, maxCur), 0, 0, 0);
            if (toDateStr(cand).compareTo(toDateStr(now)) < 0) {
                int maxNext = daysInMonth(year + 1, month0);
                cand.set(year + 1, month0, Math.min(dayOfMonth, maxNext), 0, 0, 0);
            }
            return toDateStr(cand);
        }

        static final class HolidayInfo {
            final String dateStr;
            final String name;
            final boolean isNational;
            final String key;

            HolidayInfo(String dateStr, String name, boolean isNational, String key) {
                this.dateStr = dateStr;
                this.name = name;
                this.isNational = isNational;
                this.key = key;
            }
        }

        private static final Map<Integer, Map<String, HolidayInfo>> HOLIDAY_CACHE = new HashMap<>();

        static String computeEasterDate(int year) {
            int a = year % 19;
            int b = year / 100;
            int c = year % 100;
            int d = b / 4;
            int e = b % 4;
            int f = (b + 8) / 25;
            int g = (b - f + 1) / 3;
            int h = (19 * a + b - d - g + 15) % 30;
            int i = c / 4;
            int k = c % 4;
            int l = (32 + 2 * e + 2 * i - h - k) % 7;
            int m = (a + 11 * h + 22 * l) / 451;
            int month = (h + l - 7 * m + 114) / 31;
            int day = ((h + l - 7 * m + 114) % 31) + 1;
            return year + "-" + pad2(month) + "-" + pad2(day);
        }

        static Map<String, HolidayInfo> getBrazilHolidaysForYear(int year) {
            Map<String, HolidayInfo> cached = HOLIDAY_CACHE.get(year);
            if (cached != null) return cached;
            Map<String, HolidayInfo> map = new LinkedHashMap<>();
            String y = String.valueOf(year);
            String easter = computeEasterDate(year);
            map.put(y + "-01-01", new HolidayInfo(y + "-01-01", "Confraternização Universal", true, "ano_novo"));
            String carnSeg = addDays(easter, -48);
            String carnTer = addDays(easter, -47);
            String cinzas = addDays(easter, -46);
            String sextaSanta = addDays(easter, -2);
            String corpus = addDays(easter, 60);
            map.put(carnSeg, new HolidayInfo(carnSeg, "Carnaval (Segunda)", false, "carnaval_seg"));
            map.put(carnTer, new HolidayInfo(carnTer, "Carnaval", false, "carnaval"));
            map.put(cinzas, new HolidayInfo(cinzas, "Quarta-feira de Cinzas", false, "cinzas"));
            map.put(sextaSanta, new HolidayInfo(sextaSanta, "Sexta-feira Santa", true, "sexta_santa"));
            map.put(easter, new HolidayInfo(easter, "Páscoa", false, "pascoa"));
            map.put(y + "-04-21", new HolidayInfo(y + "-04-21", "Tiradentes", true, "tiradentes"));
            map.put(y + "-05-01", new HolidayInfo(y + "-05-01", "Dia do Trabalho", true, "dia_trabalho"));
            map.put(corpus, new HolidayInfo(corpus, "Corpus Christi", false, "corpus_christi"));
            map.put(y + "-06-24", new HolidayInfo(y + "-06-24", "São João", false, "sao_joao"));
            map.put(y + "-09-07", new HolidayInfo(y + "-09-07", "Independência do Brasil", true, "independencia"));
            map.put(y + "-10-12", new HolidayInfo(y + "-10-12", "Nossa Sra. Aparecida", true, "aparecida"));
            map.put(y + "-11-02", new HolidayInfo(y + "-11-02", "Finados", true, "finados"));
            map.put(y + "-11-15", new HolidayInfo(y + "-11-15", "Proclamação da República", true, "republica"));
            map.put(y + "-11-20", new HolidayInfo(y + "-11-20", "Consciência Negra", true, "consciencia_negra"));
            map.put(y + "-12-24", new HolidayInfo(y + "-12-24", "Véspera de Natal", false, "vespera_natal"));
            map.put(y + "-12-25", new HolidayInfo(y + "-12-25", "Natal", true, "natal"));
            map.put(y + "-12-31", new HolidayInfo(y + "-12-31", "Réveillon", false, "reveillon"));
            HOLIDAY_CACHE.put(year, map);
            return map;
        }

        static HolidayInfo getHolidayInfo(String dateStr) {
            if (dateStr == null || dateStr.length() < 10) return null;
            try {
                int y = Integer.parseInt(dateStr.substring(0, 4));
                return getBrazilHolidaysForYear(y).get(dateStr);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }

        static boolean isHoliday(String dateStr) {
            HolidayInfo info = getHolidayInfo(dateStr);
            return info != null && info.isNational;
        }

        static List<HolidayInfo> getHolidaysInMonth(int year, int month0) {
            String prefix = year + "-" + pad2(month0 + 1) + "-";
            List<HolidayInfo> list = new ArrayList<>();
            for (HolidayInfo info : getBrazilHolidaysForYear(year).values()) {
                if (info.dateStr.startsWith(prefix)) list.add(info);
            }
            Collections.sort(list, Comparator.comparing(h -> h.dateStr));
            return list;
        }

        static String getNamedDateForYear(String key, int year) {
            if (key == null) return null;
            String y = String.valueOf(year);
            switch (key) {
                case "reveillon": return y + "-12-31";
                case "vespera_natal": return y + "-12-24";
                case "ano_novo": return y + "-01-01";
                case "carnaval_seg": return addDays(computeEasterDate(year), -48);
                case "carnaval": return addDays(computeEasterDate(year), -47);
                case "cinzas": return addDays(computeEasterDate(year), -46);
                case "sexta_santa": return addDays(computeEasterDate(year), -2);
                case "pascoa": return computeEasterDate(year);
                case "tiradentes": return y + "-04-21";
                case "dia_trabalho": return y + "-05-01";
                case "corpus_christi": return addDays(computeEasterDate(year), 60);
                case "sao_joao": return y + "-06-24";
                case "independencia": return y + "-09-07";
                case "aparecida": return y + "-10-12";
                case "finados": return y + "-11-02";
                case "republica": return y + "-11-15";
                case "consciencia_negra": return y + "-11-20";
                case "natal": return y + "-12-25";
                default: return null;
            }
        }

        static String getNamedDateLabel(String key) {
            if (key == null) return "";
            switch (key) {
                case "reveillon": return "Réveillon";
                case "vespera_natal": return "Véspera de Natal";
                case "ano_novo": return "Ano Novo";
                case "carnaval_seg": return "Carnaval (Segunda)";
                case "carnaval": return "Carnaval";
                case "cinzas": return "Quarta-feira de Cinzas";
                case "sexta_santa": return "Sexta-feira Santa";
                case "pascoa": return "Páscoa";
                case "tiradentes": return "Tiradentes";
                case "dia_trabalho": return "Dia do Trabalho";
                case "corpus_christi": return "Corpus Christi";
                case "sao_joao": return "São João";
                case "independencia": return "Independência do Brasil";
                case "aparecida": return "Nossa Sra. Aparecida";
                case "finados": return "Finados";
                case "republica": return "Proclamação da República";
                case "consciencia_negra": return "Consciência Negra";
                case "natal": return "Natal";
                default: return key;
            }
        }

        static String nextNamedDate(String key, Calendar refCal) {
            Calendar base = refCal != null ? refCal : Calendar.getInstance();
            String today = toDateStr(base);
            int y = base.get(Calendar.YEAR);
            String cand = getNamedDateForYear(key, y);
            if (cand == null) return null;
            if (cand.compareTo(today) < 0) {
                cand = getNamedDateForYear(key, y + 1);
            }
            return cand;
        }

        static boolean isDateExcluded(String dateStr, RecurrenceSpec rec) {
            if (dateStr == null || rec == null) return false;
            if (rec.excludeHolidays && isHoliday(dateStr)) return true;
            if (rec.excludedDates != null && rec.excludedDates.contains(dateStr)) return true;
            if (rec.excludedWeekdays != null && !rec.excludedWeekdays.isEmpty()) {
                if (rec.excludedWeekdays.contains(getDow(dateStr))) return true;
            }
            return false;
        }

        private static String rawNextOccurrenceDate(String currentDateStr, RecurrenceSpec rec) {
            String base = currentDateStr != null ? currentDateStr : todayStr();
            if (rec == null || rec.type == null) return base;
            switch (rec.type) {
                case "daily":
                    return addDays(base, 1);
                case "every_n_days":
                    return addDays(base, Math.max(1, rec.interval));
                case "weekdays": {
                    String next = addDays(base, 1);
                    while (true) {
                        int dow = getDow(next);
                        if (dow != 0 && dow != 6) return next;
                        next = addDays(next, 1);
                    }
                }
                case "weekends": {
                    String next = addDays(base, 1);
                    while (true) {
                        int dow = getDow(next);
                        if (dow == 0 || dow == 6) return next;
                        next = addDays(next, 1);
                    }
                }
                case "weekly":
                    return addDays(base, 7);
                case "every_n_weeks":
                    return addDays(base, Math.max(1, rec.interval) * 7);
                case "custom_weekdays": {
                    List<Integer> days = rec.days != null ? rec.days : Collections.emptyList();
                    if (days.isEmpty()) return addDays(base, 7);
                    String next = addDays(base, 1);
                    for (int i = 0; i < 8; i++) {
                        if (days.contains(getDow(next))) return next;
                        next = addDays(next, 1);
                    }
                    return addDays(base, 7);
                }
                case "monthly": {
                    Calendar cal = parseDateCal(base);
                    if (cal == null) cal = Calendar.getInstance();
                    int day = rec.dayOfMonth != null ? rec.dayOfMonth : cal.get(Calendar.DAY_OF_MONTH);
                    int y = cal.get(Calendar.YEAR);
                    int m = cal.get(Calendar.MONTH) + 1;
                    if (m > 11) {
                        y++;
                        m = 0;
                    }
                    int maxD = daysInMonth(y, m);
                    Calendar out = Calendar.getInstance();
                    out.set(y, m, Math.min(day, maxD), 0, 0, 0);
                    return toDateStr(out);
                }
                case "every_n_months":
                    return addMonths(base, Math.max(1, rec.interval));
                case "yearly": {
                    Calendar cal = parseDateCal(base);
                    if (cal == null) cal = Calendar.getInstance();
                    int y = cal.get(Calendar.YEAR) + 1;
                    if (rec.holidayKey != null && !rec.holidayKey.isEmpty()) {
                        String named = getNamedDateForYear(rec.holidayKey, y);
                        if (named != null) return named;
                    }
                    int m = rec.month != null ? rec.month : cal.get(Calendar.MONTH);
                    int d = rec.dayOfMonth != null ? rec.dayOfMonth : cal.get(Calendar.DAY_OF_MONTH);
                    int maxD = daysInMonth(y, m);
                    Calendar out = Calendar.getInstance();
                    out.set(y, m, Math.min(d, maxD), 0, 0, 0);
                    return toDateStr(out);
                }
                default:
                    return addDays(base, 1);
            }
        }

        static String nextOccurrenceDate(String currentDateStr, RecurrenceSpec rec) {
            String base = currentDateStr != null ? currentDateStr : todayStr();
            if (rec == null || rec.type == null) return base;
            String cand = rawNextOccurrenceDate(base, rec);
            if (!rec.hasExceptions()) return cand;
            int guard = 0;
            while (guard < 60 && cand != null && isDateExcluded(cand, rec)) {
                String next = rawNextOccurrenceDate(cand, rec);
                if (next == null || next.compareTo(cand) <= 0) break;
                cand = next;
                guard++;
            }
            return cand != null ? cand : base;
        }

        static boolean doesRecurrenceMatchDate(TaskItem task, String targetDateStr) {
            if (task == null || task.recurrence == null || task.recurrence.type == null
                || task.recurrence.type.isEmpty() || targetDateStr == null || task.dueDate == null) {
                return false;
            }
            if (targetDateStr.compareTo(task.dueDate) < 0) return false;
            Calendar bCal = parseDateCal(task.dueDate);
            Calendar tCal = parseDateCal(targetDateStr);
            if (bCal == null || tCal == null) return false;

            RecurrenceSpec rec = task.recurrence;
            if (isDateExcluded(targetDateStr, rec)) return false;
            int iv = Math.max(1, rec.interval);
            int dow = getDow(tCal);

            switch (rec.type) {
                case "daily":
                    return true;
                case "every_n_days": {
                    long diff = daysBetween(task.dueDate, targetDateStr);
                    return diff >= 0 && diff % iv == 0;
                }
                case "weekdays":
                    return dow >= 1 && dow <= 5;
                case "weekends":
                    return dow == 0 || dow == 6;
                case "weekly": {
                    int targetDow = rec.weekday != null ? rec.weekday : getDow(bCal);
                    return dow == targetDow;
                }
                case "every_n_weeks": {
                    int targetDow = rec.weekday != null ? rec.weekday : getDow(bCal);
                    if (dow != targetDow) return false;
                    long diff = daysBetween(task.dueDate, targetDateStr);
                    return diff >= 0 && (diff / 7) % iv == 0;
                }
                case "custom_weekdays":
                    return rec.days != null && rec.days.contains(dow);
                case "monthly":
                case "every_n_months": {
                    int step = "every_n_months".equals(rec.type) ? iv : 1;
                    int monthDiff = (tCal.get(Calendar.YEAR) - bCal.get(Calendar.YEAR)) * 12
                        + (tCal.get(Calendar.MONTH) - bCal.get(Calendar.MONTH));
                    if (monthDiff < 0 || monthDiff % step != 0) return false;
                    int maxD = daysInMonth(tCal.get(Calendar.YEAR), tCal.get(Calendar.MONTH));
                    if ("month_end".equals(rec.anchor)) return tCal.get(Calendar.DAY_OF_MONTH) == maxD;
                    int dom = "month_start".equals(rec.anchor) ? 1
                        : (rec.dayOfMonth != null ? rec.dayOfMonth : bCal.get(Calendar.DAY_OF_MONTH));
                    return tCal.get(Calendar.DAY_OF_MONTH) == Math.min(dom, maxD);
                }
                case "yearly": {
                    int ty = tCal.get(Calendar.YEAR);
                    int yDiff = ty - bCal.get(Calendar.YEAR);
                    if (yDiff < 0) return false;
                    if (rec.holidayKey != null && !rec.holidayKey.isEmpty()) {
                        return targetDateStr.equals(getNamedDateForYear(rec.holidayKey, ty));
                    }
                    if ("year_end".equals(rec.anchor)) return tCal.get(Calendar.MONTH) == 11 && tCal.get(Calendar.DAY_OF_MONTH) == 31;
                    if ("year_start".equals(rec.anchor)) return tCal.get(Calendar.MONTH) == 0 && tCal.get(Calendar.DAY_OF_MONTH) == 1;
                    int mo = rec.month != null ? rec.month : bCal.get(Calendar.MONTH);
                    int day = rec.dayOfMonth != null ? rec.dayOfMonth : bCal.get(Calendar.DAY_OF_MONTH);
                    if (tCal.get(Calendar.MONTH) != mo) return false;
                    int maxD = daysInMonth(ty, mo);
                    return tCal.get(Calendar.DAY_OF_MONTH) == Math.min(day, maxD);
                }
                default:
                    return false;
            }
        }

        static String getRecurrenceLabel(RecurrenceSpec rec) {
            if (rec == null || rec.type == null || rec.type.isEmpty()) return null;
            String baseLabel;
            if ("week_start".equals(rec.anchor)) baseLabel = "Todo início de semana";
            else if ("month_start".equals(rec.anchor)) baseLabel = "Todo início de mês";
            else if ("month_end".equals(rec.anchor)) baseLabel = "Todo fim de mês";
            else if ("year_start".equals(rec.anchor)) baseLabel = "Todo início de ano";
            else if ("year_end".equals(rec.anchor)) baseLabel = "Todo fim de ano";
            else switch (rec.type) {
                case "every_n_days":
                    baseLabel = rec.interval == 1 ? "Diária" : "A cada " + rec.interval + " dias";
                    break;
                case "every_n_weeks":
                    baseLabel = rec.interval == 1 ? "Semanal" : "A cada " + rec.interval + " semanas";
                    break;
                case "every_n_months":
                    baseLabel = rec.interval == 1 ? "Mensal" : "A cada " + rec.interval + " meses";
                    break;
                case "weekly":
                    if (rec.weekday != null && rec.weekday >= 0 && rec.weekday <= 6) {
                        String prefix = (rec.weekday == 0 || rec.weekday == 6) ? "Todo " : "Toda ";
                        baseLabel = prefix + WEEKDAY_NAMES_FULL[rec.weekday];
                    } else {
                        baseLabel = "Semanal";
                    }
                    break;
                case "custom_weekdays":
                    if (rec.days != null && !rec.days.isEmpty()) {
                        List<Integer> sorted = new ArrayList<>(rec.days);
                        Collections.sort(sorted);
                        if (sorted.size() == 5 && sorted.get(0) == 1 && sorted.get(4) == 5) {
                            baseLabel = "Dias úteis";
                        } else if (sorted.size() == 2 && sorted.get(0) == 0 && sorted.get(1) == 6) {
                            baseLabel = "Fins de semana";
                        } else {
                            StringBuilder sb = new StringBuilder();
                            for (int i = 0; i < sorted.size(); i++) {
                                int d = sorted.get(i);
                                if (i > 0) sb.append(i == sorted.size() - 1 ? " e " : ", ");
                                sb.append(WEEKDAY_NAMES_PLURAL[d]);
                            }
                            String res = sb.toString();
                            baseLabel = Character.toUpperCase(res.charAt(0)) + res.substring(1);
                        }
                    } else {
                        baseLabel = "Semanal";
                    }
                    break;
                case "monthly":
                    if (rec.dayOfMonth != null && rec.dayOfMonth >= 1 && rec.dayOfMonth <= 31) {
                        baseLabel = "Todo dia " + rec.dayOfMonth;
                    } else {
                        baseLabel = "Mensal";
                    }
                    break;
                case "yearly":
                    if (rec.holidayKey != null && !rec.holidayKey.isEmpty()) {
                        String lbl = getNamedDateLabel(rec.holidayKey);
                        String prefix = ("pascoa".equals(rec.holidayKey) || "sexta_santa".equals(rec.holidayKey)
                            || "vespera_natal".equals(rec.holidayKey) || "republica".equals(rec.holidayKey)
                            || "independencia".equals(rec.holidayKey) || "consciencia_negra".equals(rec.holidayKey))
                            ? "Toda " : "Todo ";
                        baseLabel = prefix + lbl;
                    } else if (rec.month != null && rec.dayOfMonth != null && rec.month >= 0 && rec.month <= 11) {
                        baseLabel = "Todo dia " + rec.dayOfMonth + " de " + MONTH_NAMES_FULL[rec.month];
                    } else {
                        baseLabel = "Anual";
                    }
                    break;
                default:
                    baseLabel = RECURRENCE_LABELS.getOrDefault(rec.type, rec.type);
                    break;
            }

            List<String> excParts = new ArrayList<>();
            if (rec.excludeHolidays) excParts.add("exc. feriados");
            if (rec.excludedWeekdays != null && !rec.excludedWeekdays.isEmpty()) {
                StringBuilder wb = new StringBuilder();
                for (int i = 0; i < rec.excludedWeekdays.size(); i++) {
                    if (i > 0) wb.append("/");
                    wb.append(WEEKDAY_NAMES_SHORT[rec.excludedWeekdays.get(i)].toLowerCase(Locale.ROOT));
                }
                excParts.add("exc. " + wb);
            }
            if (rec.excludedDates != null && !rec.excludedDates.isEmpty()) {
                int n = rec.excludedDates.size();
                excParts.add(n == 1 ? "1 exceção" : n + " exceções");
            }
            if (!excParts.isEmpty()) {
                StringBuilder sb = new StringBuilder(baseLabel);
                for (String ep : excParts) sb.append(" · ").append(ep);
                return sb.toString();
            }
            return baseLabel;
        }

        static boolean isCustomRecurrence(RecurrenceSpec rec) {
            if (rec == null || rec.type == null) return false;
            if (!RECURRENCE_LABELS.containsKey(rec.type)) return true;
            if (rec.anchor != null) return true;
            if (rec.holidayKey != null && !rec.holidayKey.isEmpty()) return true;
            if (rec.hasExceptions()) return true;
            if ("weekly".equals(rec.type) && rec.weekday != null) return true;
            if ("monthly".equals(rec.type) && rec.dayOfMonth != null) return true;
            if ("yearly".equals(rec.type) && (rec.month != null || rec.dayOfMonth != null)) return true;
            return false;
        }

        static boolean isTaskOverdue(TaskItem task, Calendar now) {
            if (task == null || task.completed || task.deletedAt != null || task.isDraft || task.dueDate == null) {
                return false;
            }
            String today = toDateStr(now);
            int cmp = task.dueDate.compareTo(today);
            if (cmp < 0) return true;
            if (cmp > 0) return false;
            if (task.dueTime != null && task.dueTime.matches("\\d{2}:\\d{2}")) {
                String curTime = pad2(now.get(Calendar.HOUR_OF_DAY)) + ":" + pad2(now.get(Calendar.MINUTE));
                return task.dueTime.compareTo(curTime) < 0;
            }
            return false;
        }

        static int countOverdueOccurrences(TaskItem task, Calendar now) {
            if (task == null || task.completed || task.deletedAt != null || task.isDraft || task.dueDate == null) {
                return 0;
            }
            if (!isTaskOverdue(task, now)) return 0;
            if (task.recurrence == null || task.recurrence.type == null || task.recurrence.type.isEmpty()) {
                return 1;
            }
            String today = toDateStr(now);
            String curTime = pad2(now.get(Calendar.HOUR_OF_DAY)) + ":" + pad2(now.get(Calendar.MINUTE));
            String cursor = task.dueDate;
            int count = 0;
            int guard = 0;
            while (guard < 400) {
                int cmp = cursor.compareTo(today);
                if (cmp > 0) break;
                if (cmp == 0) {
                    if (task.dueTime != null && task.dueTime.matches("\\d{2}:\\d{2}") && task.dueTime.compareTo(curTime) < 0) {
                        count++;
                    }
                    break;
                }
                count++;
                String next = nextOccurrenceDate(cursor, task.recurrence);
                if (next == null || next.compareTo(cursor) <= 0) break;
                cursor = next;
                guard++;
            }
            return Math.max(1, count);
        }

        static int getTaskOverdueCount(TaskItem task, Calendar now) {
            if (!isTaskOverdue(task, now)) return 0;
            if (task.recurrence != null && task.recurrence.type != null && !task.recurrence.type.isEmpty()) {
                return Math.max(task.overdueCount, countOverdueOccurrences(task, now));
            }
            return Math.max(1, task.overdueCount);
        }

        static String formatDateLabel(String dateStr, String timeStr) {
            if (dateStr == null || dateStr.isEmpty()) return "Sem data";
            String today = todayStr();
            String tomorrow = addDays(today, 1);
            String yesterday = addDays(today, -1);
            String base;
            if (dateStr.equals(today)) base = "Hoje";
            else if (dateStr.equals(tomorrow)) base = "Amanhã";
            else if (dateStr.equals(yesterday)) base = "Ontem";
            else {
                Calendar d = parseDateCal(dateStr);
                if (d == null) base = dateStr;
                else {
                    int curYear = Calendar.getInstance().get(Calendar.YEAR);
                    base = d.get(Calendar.DAY_OF_MONTH) + " " + MONTH_NAMES_SHORT[d.get(Calendar.MONTH)];
                    if (d.get(Calendar.YEAR) != curYear) {
                        base += " " + d.get(Calendar.YEAR);
                    }
                }
            }
            return (timeStr != null && !timeStr.isEmpty()) ? base + " · " + timeStr : base;
        }

        static String formatDateFull(String dateStr) {
            Calendar d = parseDateCal(dateStr);
            if (d == null) return "";
            String wd = WEEKDAY_NAMES_FULL[getDow(d)];
            wd = Character.toUpperCase(wd.charAt(0)) + wd.substring(1);
            return wd + ", " + d.get(Calendar.DAY_OF_MONTH) + " de " + MONTH_NAMES_FULL[d.get(Calendar.MONTH)];
        }

        static String formatShortDate(String dateStr) {
            Calendar d = parseDateCal(dateStr);
            if (d == null) return "";
            return pad2(d.get(Calendar.DAY_OF_MONTH)) + "/" + pad2(d.get(Calendar.MONTH) + 1);
        }

        static String formatMonthYear(int year, int month0) {
            return MONTH_NAMES_CAP[Math.max(0, Math.min(11, month0))] + " de " + year;
        }

        static String formatDateTimeIso(long ts) {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
            return sdf.format(new Date(ts));
        }

        static String formatBackupTimestamp(Date d) {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
            return sdf.format(d);
        }

        static String formatBackupFilenameTimestamp(Date d) {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US);
            return sdf.format(d);
        }

        static int daysRemainingInTrash(Long deletedAt) {
            if (deletedAt == null) return 30;
            long remainingMs = deletedAt + TRASH_RETENTION_MS - System.currentTimeMillis();
            return (int) Math.max(0, Math.ceil(remainingMs / (24.0 * 60.0 * 60.0 * 1000.0)));
        }

        static final class CalendarDay {
            final String dateStr;
            final int dayNumber;
            final boolean isCurrentMonth;
            final boolean isToday;

            CalendarDay(String dateStr, int dayNumber, boolean isCurrentMonth, boolean isToday) {
                this.dateStr = dateStr;
                this.dayNumber = dayNumber;
                this.isCurrentMonth = isCurrentMonth;
                this.isToday = isToday;
            }
        }

        static List<CalendarDay> getCalendarMonthDays(int year, int month0) {
            Calendar first = Calendar.getInstance();
            first.set(year, month0, 1, 0, 0, 0);
            int startDow = getDow(first);
            int totalDays = daysInMonth(year, month0);
            String today = todayStr();
            List<CalendarDay> cells = new ArrayList<>(42);

            int prevYear = month0 == 0 ? year - 1 : year;
            int prevMonth = month0 == 0 ? 11 : month0 - 1;
            int prevTotal = daysInMonth(prevYear, prevMonth);

            for (int i = startDow - 1; i >= 0; i--) {
                int dayNum = prevTotal - i;
                Calendar c = Calendar.getInstance();
                c.set(prevYear, prevMonth, dayNum, 0, 0, 0);
                String ds = toDateStr(c);
                cells.add(new CalendarDay(ds, dayNum, false, ds.equals(today)));
            }

            for (int dayNum = 1; dayNum <= totalDays; dayNum++) {
                Calendar c = Calendar.getInstance();
                c.set(year, month0, dayNum, 0, 0, 0);
                String ds = toDateStr(c);
                cells.add(new CalendarDay(ds, dayNum, true, ds.equals(today)));
            }

            int nextYear = month0 == 11 ? year + 1 : year;
            int nextMonth = month0 == 11 ? 0 : month0 + 1;
            int remaining = cells.size() <= 35 ? 35 - cells.size() : 42 - cells.size();
            for (int dayNum = 1; dayNum <= remaining; dayNum++) {
                Calendar c = Calendar.getInstance();
                c.set(nextYear, nextMonth, dayNum, 0, 0, 0);
                String ds = toDateStr(c);
                cells.add(new CalendarDay(ds, dayNum, false, ds.equals(today)));
            }
            return cells;
        }
    }

    static final class HighlightSpan {
        final int start;
        final int end;
        final String type; // "schedule", "tag", "priority-low", "priority-medium", "priority-high", "draft", "steps"

        HighlightSpan(int start, int end, String type) {
            this.start = start;
            this.end = end;
            this.type = type;
        }
    }

    static final class NlpOptions {
        boolean ignoreDraft = false;
        boolean ignorePriority = false;
        boolean ignoreTags = false;
        boolean ignoreSchedule = false;
        boolean ignoreSteps = false;
    }

    static final class NlpParseResult {
        String rawText = "";
        String cleanTitle = "";
        String dueDate = null;
        String dueTime = null;
        RecurrenceSpec recurrence = null;
        boolean isDraft = false;
        String priority = null; // null, "low", "medium", "high"
        List<String> tagNames = new ArrayList<>();
        List<String> stepTitles = new ArrayList<>();
        List<HighlightSpan> highlights = new ArrayList<>();
        boolean hasSchedule = false;
        boolean hasPriority = false;
        boolean hasTags = false;
        boolean hasDraft = false;
        boolean hasSteps = false;
    }

    static final class NlpEngine {
        private static final Map<String, Integer> WEEKDAYS_MAP = new HashMap<>();
        private static final Map<String, Integer> MONTHS_MAP = new HashMap<>();
        private static final Map<String, Integer> PT_NUM_WORDS = new HashMap<>();
        static {
            WEEKDAYS_MAP.put("domingo", 0); WEEKDAYS_MAP.put("domingos", 0); WEEKDAYS_MAP.put("dom", 0);
            WEEKDAYS_MAP.put("segunda", 1); WEEKDAYS_MAP.put("segundas", 1); WEEKDAYS_MAP.put("segunda-feira", 1); WEEKDAYS_MAP.put("2a", 1); WEEKDAYS_MAP.put("2a-feira", 1); WEEKDAYS_MAP.put("seg", 1);
            WEEKDAYS_MAP.put("terca", 2); WEEKDAYS_MAP.put("tercas", 2); WEEKDAYS_MAP.put("terca-feira", 2); WEEKDAYS_MAP.put("3a", 2); WEEKDAYS_MAP.put("3a-feira", 2); WEEKDAYS_MAP.put("ter", 2);
            WEEKDAYS_MAP.put("quarta", 3); WEEKDAYS_MAP.put("quartas", 3); WEEKDAYS_MAP.put("quarta-feira", 3); WEEKDAYS_MAP.put("4a", 3); WEEKDAYS_MAP.put("4a-feira", 3); WEEKDAYS_MAP.put("qua", 3);
            WEEKDAYS_MAP.put("quinta", 4); WEEKDAYS_MAP.put("quintas", 4); WEEKDAYS_MAP.put("quinta-feira", 4); WEEKDAYS_MAP.put("5a", 4); WEEKDAYS_MAP.put("5a-feira", 4); WEEKDAYS_MAP.put("qui", 4);
            WEEKDAYS_MAP.put("sexta", 5); WEEKDAYS_MAP.put("sextas", 5); WEEKDAYS_MAP.put("sexta-feira", 5); WEEKDAYS_MAP.put("6a", 5); WEEKDAYS_MAP.put("6a-feira", 5); WEEKDAYS_MAP.put("sex", 5);
            WEEKDAYS_MAP.put("sabado", 6); WEEKDAYS_MAP.put("sabados", 6); WEEKDAYS_MAP.put("sab", 6);

            PT_NUM_WORDS.put("um", 1); PT_NUM_WORDS.put("uma", 1); PT_NUM_WORDS.put("dois", 2); PT_NUM_WORDS.put("duas", 2);
            PT_NUM_WORDS.put("tres", 3); PT_NUM_WORDS.put("quatro", 4); PT_NUM_WORDS.put("cinco", 5); PT_NUM_WORDS.put("seis", 6);
            PT_NUM_WORDS.put("sete", 7); PT_NUM_WORDS.put("oito", 8); PT_NUM_WORDS.put("nove", 9); PT_NUM_WORDS.put("dez", 10);
            PT_NUM_WORDS.put("onze", 11); PT_NUM_WORDS.put("doze", 12); PT_NUM_WORDS.put("quinze", 15); PT_NUM_WORDS.put("vinte", 20);
            PT_NUM_WORDS.put("trinta", 30);

            MONTHS_MAP.put("janeiro", 0); MONTHS_MAP.put("jan", 0);
            MONTHS_MAP.put("fevereiro", 1); MONTHS_MAP.put("fev", 1);
            MONTHS_MAP.put("marco", 2); MONTHS_MAP.put("mar", 2);
            MONTHS_MAP.put("abril", 3); MONTHS_MAP.put("abr", 3);
            MONTHS_MAP.put("maio", 4); MONTHS_MAP.put("mai", 4);
            MONTHS_MAP.put("junho", 5); MONTHS_MAP.put("jun", 5);
            MONTHS_MAP.put("julho", 6); MONTHS_MAP.put("jul", 6);
            MONTHS_MAP.put("agosto", 7); MONTHS_MAP.put("ago", 7);
            MONTHS_MAP.put("setembro", 8); MONTHS_MAP.put("set", 8);
            MONTHS_MAP.put("outubro", 9); MONTHS_MAP.put("out", 9);
            MONTHS_MAP.put("novembro", 10); MONTHS_MAP.put("nov", 10);
            MONTHS_MAP.put("dezembro", 11); MONTHS_MAP.put("dez", 11);
        }

        private static Integer parsePtNumber(String tok) {
            if (tok == null || tok.isEmpty()) return null;
            String low = tok.toLowerCase(Locale.ROOT);
            if (low.matches("\\d+")) {
                try { return Integer.parseInt(low); } catch (Exception e) { return null; }
            }
            return PT_NUM_WORDS.get(low);
        }

        private static final class NormText {
            final String clean;
            final int[] origStart;
            final int[] origEnd;

            NormText(String clean, int[] origStart, int[] origEnd) {
                this.clean = clean;
                this.origStart = origStart;
                this.origEnd = origEnd;
            }
        }

        private static NormText stripAccentsWithMap(String text) {
            StringBuilder clean = new StringBuilder(text.length());
            int cap = Math.max(16, text.length() + 4);
            int[] starts = new int[cap];
            int[] ends = new int[cap];
            int cIdx = 0;
            for (int i = 0; i < text.length(); i++) {
                char ch = text.charAt(i);
                String norm = Normalizer.normalize(String.valueOf(ch), Normalizer.Form.NFD);
                for (int j = 0; j < norm.length(); j++) {
                    char nc = norm.charAt(j);
                    if (nc >= '\u0300' && nc <= '\u036f') continue;
                    char lc = Character.toLowerCase(nc);
                    clean.append(lc);
                    if (cIdx >= starts.length) {
                        int newCap = starts.length * 2;
                        starts = Arrays.copyOf(starts, newCap);
                        ends = Arrays.copyOf(ends, newCap);
                    }
                    starts[cIdx] = i;
                    ends[cIdx] = i + 1;
                    cIdx++;
                }
            }
            return new NormText(clean.toString(), starts, ends);
        }

        private static int toRawStart(NormText nt, int cStart, int rawLen) {
            if (cStart <= 0) return 0;
            if (cStart >= nt.clean.length() || cStart >= nt.origStart.length) return rawLen;
            return nt.origStart[cStart];
        }

        private static int toRawEnd(NormText nt, int cEnd, int rawLen) {
            if (cEnd <= 0) return 0;
            if (cEnd >= nt.clean.length() || (cEnd - 1) >= nt.origEnd.length) return rawLen;
            return nt.origEnd[cEnd - 1];
        }

        private static boolean isMasked(boolean[] mask, int start, int end) {
            for (int i = Math.max(0, start); i < Math.min(mask.length, end); i++) {
                if (mask[i]) return true;
            }
            return false;
        }

        private static void applyMask(boolean[] mask, int start, int end) {
            for (int i = Math.max(0, start); i < Math.min(mask.length, end); i++) {
                mask[i] = true;
            }
        }

        private static Integer parsePtHour(String hStr) {
            try {
                int h = Integer.parseInt(hStr);
                return (h >= 0 && h <= 23) ? h : null;
            } catch (Exception e) {
                return null;
            }
        }

        private static Integer parsePtMin(String mStr) {
            if (mStr == null || mStr.isEmpty()) return 0;
            try {
                int m = Integer.parseInt(mStr);
                return (m >= 0 && m <= 59) ? m : null;
            } catch (Exception e) {
                return null;
            }
        }

        private static final class StepMatch {
            final int num;
            final int start;
            final int contentStart;

            StepMatch(int num, int start, int contentStart) {
                this.num = num;
                this.start = start;
                this.contentStart = contentStart;
            }
        }

        static NlpParseResult parse(String input, NlpOptions opts) {
            NlpParseResult res = new NlpParseResult();
            if (input == null) return res;
            res.rawText = input;
            int rawLen = input.length();
            if (rawLen == 0) return res;
            if (opts == null) opts = new NlpOptions();

            boolean[] mask = new boolean[rawLen];
            boolean[] metaMask = new boolean[rawLen];

            // 1. Leading cluster (!, #tag, :1, :2, :3 glued together at start)
            Matcher leadMatcher = Pattern.compile("^\\s*((?:!|#[\\p{L}\\p{N}_-]+|:[123])+)\\s*").matcher(input);
            if (leadMatcher.find()) {
                String cluster = leadMatcher.group(1);
                int clusterStart = leadMatcher.start(1);
                Matcher tokMatcher = Pattern.compile("(!|#[\\p{L}\\p{N}_-]+|:[123])").matcher(cluster);
                boolean matchedAnyInCluster = false;
                while (tokMatcher.find()) {
                    String tok = tokMatcher.group(1);
                    int s = clusterStart + tokMatcher.start(1);
                    int e = clusterStart + tokMatcher.end(1);
                    if ("!".equals(tok) && !opts.ignoreDraft) {
                        res.isDraft = true;
                        res.hasDraft = true;
                        res.highlights.add(new HighlightSpan(s, e, "draft"));
                        applyMask(mask, s, e);
                        applyMask(metaMask, s, e);
                        matchedAnyInCluster = true;
                    } else if (tok.startsWith("#") && !opts.ignoreTags && tok.length() > 1) {
                        String tName = tok.substring(1);
                        addUniqueTag(res.tagNames, tName);
                        res.hasTags = true;
                        res.highlights.add(new HighlightSpan(s, e, "tag"));
                        applyMask(mask, s, e);
                        applyMask(metaMask, s, e);
                        matchedAnyInCluster = true;
                    } else if (tok.startsWith(":") && !opts.ignorePriority) {
                        String prio = ":3".equals(tok) ? "high" : ":2".equals(tok) ? "medium" : "low";
                        res.priority = prio;
                        res.hasPriority = true;
                        res.highlights.add(new HighlightSpan(s, e, "priority-" + prio));
                        applyMask(mask, s, e);
                        applyMask(metaMask, s, e);
                        matchedAnyInCluster = true;
                    }
                }
                if (matchedAnyInCluster) {
                    applyMask(mask, leadMatcher.start(), leadMatcher.end());
                    applyMask(metaMask, leadMatcher.start(), leadMatcher.end());
                }
            }

            // 2. Inline tags (#tag) anywhere in text
            if (!opts.ignoreTags) {
                Matcher tagMatcher = Pattern.compile("(?:^|\\s)(#[\\p{L}\\p{N}_-]{1,40})").matcher(input);
                while (tagMatcher.find()) {
                    int s = tagMatcher.start(1);
                    int e = tagMatcher.end(1);
                    if (!isMasked(mask, s, e)) {
                        String tName = tagMatcher.group(1).substring(1);
                        addUniqueTag(res.tagNames, tName);
                        res.hasTags = true;
                        res.highlights.add(new HighlightSpan(s, e, "tag"));
                        applyMask(mask, s, e);
                        applyMask(metaMask, s, e);
                    }
                }
            }

            // 3. Inline priority (:1 :2 :3) anywhere standalone
            if (!opts.ignorePriority) {
                Matcher prioMatcher = Pattern.compile("(?:^|\\s)(:[123])(?=\\s|$|[.,;!?])").matcher(input);
                while (prioMatcher.find()) {
                    int s = prioMatcher.start(1);
                    int e = prioMatcher.end(1);
                    if (!isMasked(mask, s, e)) {
                        String tok = prioMatcher.group(1);
                        String prio = ":3".equals(tok) ? "high" : ":2".equals(tok) ? "medium" : "low";
                        res.priority = prio;
                        res.hasPriority = true;
                        res.highlights.add(new HighlightSpan(s, e, "priority-" + prio));
                        applyMask(mask, s, e);
                        applyMask(metaMask, s, e);
                    }
                }
            }

            // 4. Inline numbered steps (e.g. "1. passo um, 2. passo dois" or ": 1. passo")
            if (!opts.ignoreSteps) {
                Matcher sm = Pattern.compile("(?:^|[\\s,:;])(\\d{1,2})\\.\\s+").matcher(input);
                List<StepMatch> stepMatches = new ArrayList<>();
                while (sm.find()) {
                    int numStart = sm.start(1);
                    int contentStart = sm.end();
                    if (!isMasked(mask, numStart, contentStart)) {
                        int num = Integer.parseInt(sm.group(1));
                        if (num >= 1 && num <= 30) {
                            stepMatches.add(new StepMatch(num, numStart, contentStart));
                        }
                    }
                }
                boolean hasColonBeforeFirst = false;
                if (stepMatches.size() == 1 && stepMatches.get(0).num == 1 && stepMatches.get(0).start > 0) {
                    String prefixSub = input.substring(0, stepMatches.get(0).start).trim();
                    hasColonBeforeFirst = prefixSub.endsWith(":");
                }
                if (stepMatches.size() >= 2 || hasColonBeforeFirst) {
                    int blockStart = stepMatches.get(0).start;
                    if (blockStart > 0) {
                        int look = blockStart - 1;
                        while (look >= 0 && Character.isWhitespace(input.charAt(look))) look--;
                        if (look >= 0 && input.charAt(look) == ':') {
                            blockStart = look;
                        }
                    }
                    final Map<Integer, String> collected = new HashMap<>();
                    List<Integer> orderNums = new ArrayList<>();
                    for (int i = 0; i < stepMatches.size(); i++) {
                        StepMatch cur = stepMatches.get(i);
                        int nextStart = (i + 1 < stepMatches.size()) ? stepMatches.get(i + 1).start : rawLen;
                        String rawSeg = input.substring(cur.contentStart, nextStart).trim();
                        rawSeg = rawSeg.replaceAll("[,;\\s]+$", "").trim();
                        if (!rawSeg.isEmpty()) {
                            collected.put(cur.num, rawSeg);
                            orderNums.add(cur.num);
                        }
                    }
                    if (collected.size() >= 2 || hasColonBeforeFirst) {
                        Collections.sort(orderNums);
                        for (int n : orderNums) {
                            res.stepTitles.add(collected.get(n));
                        }
                        if (!res.stepTitles.isEmpty()) {
                            res.hasSteps = true;
                            res.highlights.add(new HighlightSpan(blockStart, rawLen, "steps"));
                            applyMask(mask, blockStart, rawLen);
                            applyMask(metaMask, blockStart, rawLen);
                        }
                    }
                }
            }

            // 5. Natural schedule parsing on unmasked text
            if (!opts.ignoreSchedule) {
                NormText nt = stripAccentsWithMap(input);
                String clean = nt.clean;
                Calendar now = Calendar.getInstance();
                String today = DateUtils.toDateStr(now);

                // Helper range reservation inside clean string
                List<int[]> schedRawRanges = new ArrayList<>();
                List<int[]> holidayRawRanges = new ArrayList<>();
                List<int[]> exceptionRawRanges = new ArrayList<>();

                // 5a. Recurrence rules
                Matcher m;
                String numWordPat = "(?:\\d{1,3}|um|uma|dois|duas|tres|quatro|cinco|seis|sete|oito|nove|dez|onze|doze|quinze|vinte|trinta)";
                String wdPatList = "(?:domingos?|dom|segundas?(?:-feira)?|2a-feira|seg|tercas?(?:-feira)?|3a-feira|ter|quartas?(?:-feira)?|4a-feira|qua|quintas?(?:-feira)?|5a-feira|qui|sextas?(?:-feira)?|6a-feira|sex|sabados?|sab)";

                // "todo inicio/comeco/fim/final/ultimo dia/primeiro dia de/da/do semana/mes/ano"
                m = Pattern.compile("\\b(?:tod[oa]s?\\s+(?:os\\s+|as\\s+)?|a\\s+cada\\s+)(?:(?:o|a)\\s+)?(inicio|comeco|fim|final|ultimo\\s+dia|primeiro\\s+dia)\\s+(?:da|de|do)\\s+(semana|mes|ano)\\b").matcher(clean);
                if (m.find()) {
                    int rs = toRawStart(nt, m.start(), rawLen);
                    int re = toRawEnd(nt, m.end(), rawLen);
                    if (!isMasked(mask, rs, re)) {
                        String edge = m.group(1);
                        String unit = m.group(2);
                        boolean isStart = "inicio".equals(edge) || "comeco".equals(edge) || edge.startsWith("primeiro");
                        RecurrenceSpec rec = new RecurrenceSpec();
                        if ("semana".equals(unit)) {
                            rec.type = "weekly";
                            rec.weekday = isStart ? 1 : 5;
                            rec.anchor = isStart ? "week_start" : null;
                            res.dueDate = DateUtils.nextRecurringWeekdayDate(rec.weekday, now);
                        } else if ("mes".equals(unit)) {
                            rec.type = "monthly";
                            if (isStart) {
                                rec.dayOfMonth = 1;
                                rec.anchor = "month_start";
                                res.dueDate = DateUtils.nextMonthlyDayDate(1, now);
                            } else {
                                rec.dayOfMonth = 31;
                                rec.anchor = "month_end";
                                res.dueDate = DateUtils.nextMonthEndDate(now, 0);
                            }
                        } else {
                            rec.type = "yearly";
                            if (isStart) {
                                rec.month = 0;
                                rec.dayOfMonth = 1;
                                rec.anchor = "year_start";
                                res.dueDate = DateUtils.nextYearlyDate(0, 1, now);
                            } else {
                                rec.month = 11;
                                rec.dayOfMonth = 31;
                                rec.anchor = "year_end";
                                res.dueDate = DateUtils.nextYearlyDate(11, 31, now);
                            }
                        }
                        res.recurrence = rec;
                        applyMask(mask, rs, re);
                        res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                    }
                }

                // "dia sim dia nao"
                if (res.recurrence == null) {
                    m = Pattern.compile("\\b(?:um\\s+)?dia\\s+sim\\s*,?\\s*(?:um\\s+)?dia\\s+nao\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            RecurrenceSpec rec = new RecurrenceSpec();
                            rec.type = "every_n_days";
                            rec.interval = 2;
                            res.recurrence = rec;
                            res.dueDate = today;
                            applyMask(mask, rs, re);
                            res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                        }
                    }
                }

                // "semana sim semana nao"
                if (res.recurrence == null) {
                    m = Pattern.compile("\\b(?:uma\\s+)?semana\\s+sim\\s*,?\\s*(?:uma\\s+)?semana\\s+nao\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            RecurrenceSpec rec = new RecurrenceSpec();
                            rec.type = "every_n_weeks";
                            rec.interval = 2;
                            res.recurrence = rec;
                            res.dueDate = today;
                            applyMask(mask, rs, re);
                            res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                        }
                    }
                }

                // "todos os dias" / "todo santo dia" / "cada dia" / "diariamente" / "1x por dia"
                if (res.recurrence == null) {
                    m = Pattern.compile("\\b(?:todos?\\s+os\\s+dias|todo\\s+(?:santo\\s+)?dia(?!\\s*\\d)|cada\\s+dia|diariamente|por\\s+dia|(?:1x|uma\\s+vez)\\s+(?:por|ao)\\s+dia)\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            RecurrenceSpec rec = new RecurrenceSpec();
                            rec.type = "daily";
                            res.recurrence = rec;
                            res.dueDate = today;
                            applyMask(mask, rs, re);
                            res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                        }
                    }
                }

                // "dias uteis" / "de segunda a sexta"
                if (res.recurrence == null) {
                    m = Pattern.compile("\\b(?:(?:nos|todos\\s+os|em)\\s+)?(?:dias\\s+uteis|(?:de\\s+)?segunda(?:-feira)?\\s+a\\s+sexta(?:-feira)?)\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            RecurrenceSpec rec = new RecurrenceSpec();
                            rec.type = "weekdays";
                            res.recurrence = rec;
                            res.dueDate = DateUtils.nextCustomWeekdayDate(Arrays.asList(1, 2, 3, 4, 5), now);
                            applyMask(mask, rs, re);
                            res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                        }
                    }
                }

                // "de segunda a sabado" / "de terca a sexta" / "de terca a sabado"
                if (res.recurrence == null) {
                    m = Pattern.compile("\\b(?:de\\s+)?(segunda(?:-feira)?|terca(?:-feira)?)\\s+a\\s+(sexta(?:-feira)?|sabado)\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            int sIdx = m.group(1).startsWith("terca") ? 2 : 1;
                            int eIdx = m.group(2).startsWith("sabado") ? 6 : 5;
                            List<Integer> dows = new ArrayList<>();
                            for (int d = sIdx; d <= eIdx; d++) dows.add(d);
                            RecurrenceSpec rec = new RecurrenceSpec();
                            rec.type = "custom_weekdays";
                            rec.days = dows;
                            res.recurrence = rec;
                            res.dueDate = DateUtils.nextCustomWeekdayDate(dows, now);
                            applyMask(mask, rs, re);
                            res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                        }
                    }
                }

                // "fins de semana" / "todo fds" / "sabados e domingos"
                if (res.recurrence == null) {
                    m = Pattern.compile("\\b(?:(?:nos|aos|todos?\\s+os?|todo)\\s+)?(?:fins?\\s+de\\s+semana|finais?\\s+de\\s+semana|fds|sabados?\\s+e\\s+domingos?|domingos?\\s+e\\s+sabados?)\\b").matcher(clean);
                    if (m.find()) {
                        String fullWe = m.group();
                        boolean isOneOffWe = fullWe.matches("^(?:esse|este|nesse|neste|proximo)\\b.*")
                            || (!fullWe.matches("^(?:nos|aos|todos?|todo)\\b.*") && !fullWe.matches(".*(?:finais|fins)\\s+de\\s+semana.*"));
                        if (!isOneOffWe) {
                            int rs = toRawStart(nt, m.start(), rawLen);
                            int re = toRawEnd(nt, m.end(), rawLen);
                            if (!isMasked(mask, rs, re)) {
                                RecurrenceSpec rec = new RecurrenceSpec();
                                rec.type = "weekends";
                                res.recurrence = rec;
                                res.dueDate = DateUtils.nextWeekendDate(now);
                                applyMask(mask, rs, re);
                                res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                            }
                        }
                    }
                }

                // "quinzenalmente" / "bimestralmente" / "trimestralmente" / "semestralmente"
                if (res.recurrence == null) {
                    m = Pattern.compile("\\b(quinzenalmente|quinzenal|a\\s+cada\\s+quinzena|de\\s+quinzena\\s+em\\s+quinzena|bimestralmente|a\\s+cada\\s+bimestre|trimestralmente|a\\s+cada\\s+trimestre|semestralmente|a\\s+cada\\s+semestre)\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            String tok = m.group(1);
                            RecurrenceSpec rec = new RecurrenceSpec();
                            if (tok.contains("quinzen")) { rec.type = "every_n_days"; rec.interval = 15; }
                            else if (tok.contains("bimestr")) { rec.type = "every_n_months"; rec.interval = 2; }
                            else if (tok.contains("trimestr")) { rec.type = "every_n_months"; rec.interval = 3; }
                            else { rec.type = "every_n_months"; rec.interval = 6; }
                            res.recurrence = rec;
                            res.dueDate = today;
                            applyMask(mask, rs, re);
                            res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                        }
                    }
                }

                // "a cada N dias/semanas/meses/anos" / "de N em N dias"
                if (res.recurrence == null) {
                    m = Pattern.compile("\\b(?:a\\s+cada\\s+(" + numWordPat + ")|de\\s+(" + numWordPat + ")\\s+em\\s+" + numWordPat + ")\\s+(dias?|semanas?|mes(?:es)?|anos?)\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            Integer nRaw = parsePtNumber(m.group(1) != null ? m.group(1) : m.group(2));
                            int n = Math.max(1, nRaw != null ? nRaw : 1);
                            String unit = m.group(3);
                            RecurrenceSpec rec = new RecurrenceSpec();
                            rec.interval = n;
                            if (unit.startsWith("dia")) {
                                rec.type = n == 1 ? "daily" : "every_n_days";
                            } else if (unit.startsWith("semana")) {
                                rec.type = n == 1 ? "weekly" : "every_n_weeks";
                            } else if (unit.startsWith("mes")) {
                                rec.type = n == 1 ? "monthly" : "every_n_months";
                            } else {
                                rec.type = "yearly";
                            }
                            res.recurrence = rec;
                            res.dueDate = today;
                            applyMask(mask, rs, re);
                            res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                        }
                    }
                }

                // "toda seg, qua e sex" / "toda 2a-feira" / "todas as segundas e quartas" / "aos domingos"
                if (res.recurrence == null) {
                    m = Pattern.compile("\\b(?:tod[ao]s?\\s+(?:as\\s+|os\\s+)?|aos\\s+)(" + wdPatList + "(?:\\s*(?:,|e)\\s*" + wdPatList + ")*)\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            Matcher wm = Pattern.compile("\\b(" + wdPatList + ")\\b").matcher(m.group(1));
                            List<Integer> dows = new ArrayList<>();
                            while (wm.find()) {
                                Integer dow = WEEKDAYS_MAP.get(wm.group(1));
                                if (dow != null && !dows.contains(dow)) dows.add(dow);
                            }
                            if (dows.size() == 1) {
                                RecurrenceSpec rec = new RecurrenceSpec();
                                rec.type = "weekly";
                                rec.weekday = dows.get(0);
                                res.recurrence = rec;
                                res.dueDate = DateUtils.nextRecurringWeekdayDate(rec.weekday, now);
                                applyMask(mask, rs, re);
                                res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                            } else if (dows.size() > 1) {
                                Collections.sort(dows);
                                RecurrenceSpec rec = new RecurrenceSpec();
                                rec.type = "custom_weekdays";
                                rec.days = dows;
                                res.recurrence = rec;
                                res.dueDate = DateUtils.nextCustomWeekdayDate(dows, now);
                                applyMask(mask, rs, re);
                                res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                            }
                        }
                    }
                }

                // "todo dia 15" / "todo dia 10 de maio" / "dia 15 de todo mes"
                if (res.recurrence == null) {
                    m = Pattern.compile("\\b(?:tod[oa]\\s+(?:o\\s+)?dia\\s+(\\d{1,2})(?:\\s+de\\s+(janeiro|fevereiro|marco|abril|maio|junho|julho|agosto|setembro|outubro|novembro|dezembro|jan|fev|mar|abr|mai|jun|jul|ago|set|out|nov|dez))?|dia\\s+(\\d{1,2})\\s+de\\s+(?:todo|cada)\\s+mes)\\b").matcher(clean);
                    if (m.find()) {
                        int day = Integer.parseInt(m.group(1) != null ? m.group(1) : m.group(3));
                        if (day >= 1 && day <= 31) {
                            int rs = toRawStart(nt, m.start(), rawLen);
                            int re = toRawEnd(nt, m.end(), rawLen);
                            if (!isMasked(mask, rs, re)) {
                                String monthName = m.group(2);
                                RecurrenceSpec rec = new RecurrenceSpec();
                                if (monthName != null && MONTHS_MAP.containsKey(monthName)) {
                                    rec.type = "yearly";
                                    rec.month = MONTHS_MAP.get(monthName);
                                    rec.dayOfMonth = day;
                                    res.dueDate = DateUtils.nextYearlyDate(rec.month, day, now);
                                } else {
                                    rec.type = "monthly";
                                    rec.dayOfMonth = day;
                                    res.dueDate = DateUtils.nextMonthlyDayDate(day, now);
                                }
                                res.recurrence = rec;
                                applyMask(mask, rs, re);
                                res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                            }
                        }
                    }
                }

                // "semanalmente / toda santa semana / 1x por semana / mensalmente / todo mes / anualmente / todo ano"
                if (res.recurrence == null) {
                    m = Pattern.compile("\\b(semanalmente|toda\\s+(?:santa\\s+)?semana|cada\\s+semana|por\\s+semana|(?:1x|uma\\s+vez)\\s+(?:por|na)\\s+semana|mensalmente|todo\\s+mes|cada\\s+mes|por\\s+mes|(?:1x|uma\\s+vez)\\s+(?:por|no)\\s+mes|anualmente|todo\\s+ano|cada\\s+ano|por\\s+ano|(?:1x|uma\\s+vez)\\s+(?:por|no)\\s+ano)\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            String phrase = m.group(1);
                            RecurrenceSpec rec = new RecurrenceSpec();
                            if (phrase.contains("seman")) rec.type = "weekly";
                            else if (phrase.contains("mes") || phrase.contains("mensal")) rec.type = "monthly";
                            else rec.type = "yearly";
                            res.recurrence = rec;
                            res.dueDate = today;
                            applyMask(mask, rs, re);
                            res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                        }
                    }
                }

                // Named Brazilian holidays / commemorative dates rules
                String[][] namedHolidayRules = {
                    {"vespera_natal", "\\b(?:(?:na|no|para\\s+a|pra|pro|em)\\s+)?vespera\\s+de\\s+natal\\b"},
                    {"vespera_natal", "\\b(?:(?:na|no|para\\s+a|pra|pro|em)\\s+)?noite\\s+de\\s+natal\\b"},
                    {"reveillon", "\\b(?:(?:na|no|para\\s+o|pro|pra|em)\\s+)?(?:reveillon|vespera\\s+de\\s+ano[\\s-]+novo|virada\\s+de\\s+ano|virada\\s+do\\s+ano)\\b"},
                    {"ano_novo", "\\b(?:(?:na|no|para\\s+o|pro|pra|em)\\s+)?(?:ano[\\s-]+novo|confraternizacao(?:\\s+universal)?)\\b"},
                    {"carnaval_seg", "\\b(?:(?:na|no|para\\s+a|pra|pro|em)\\s+)?segunda(?:-feira)?\\s+de\\s+carnaval\\b"},
                    {"carnaval", "\\b(?:(?:na|no|para\\s+o|pro|pra|em)\\s+)?(?:terca(?:-feira)?\\s+de\\s+)?carnaval\\b"},
                    {"cinzas", "\\b(?:(?:na|no|para\\s+a|pra|pro|em)\\s+)?quarta(?:-feira)?\\s+de\\s+cinzas\\b"},
                    {"sexta_santa", "\\b(?:(?:na|no|para\\s+a|pra|pro|em)\\s+)?(?:sexta(?:-feira)?\\s+santa|paixao\\s+de\\s+cristo)\\b"},
                    {"pascoa", "\\b(?:(?:na|no|para\\s+a|pra|pro|em)\\s+)?(?:domingo\\s+de\\s+)?pascoa\\b"},
                    {"tiradentes", "\\b(?:(?:na|no|para\\s+o|pro|pra|em)\\s+)?(?:feriado\\s+de\\s+)?tiradentes\\b"},
                    {"dia_trabalho", "\\b(?:(?:na|no|para\\s+o|pro|pra|em)\\s+)?dia\\s+do\\s+trabalh(?:o|ador)\\b"},
                    {"corpus_christi", "\\b(?:(?:na|no|para\\s+o|pro|pra|em)\\s+)?corpus\\s+christi\\b"},
                    {"sao_joao", "\\b(?:(?:na|no|para\\s+o|pro|pra|em)\\s+)?(?:dia\\s+de\\s+)?(?:sao\\s+joao|festa\\s+junina)\\b"},
                    {"independencia", "\\b(?:(?:na|no|para\\s+a|pra|pro|em)\\s+)?(?:(?:dia\\s+da\\s+)?independencia(?:\\s+do\\s+brasil)?|7\\s+de\\s+setembro)\\b"},
                    {"aparecida", "\\b(?:(?:na|no|para\\s+a|pra|pro|em)\\s+)?(?:nossa\\s+senhora\\s+aparecida|dia\\s+das\\s+criancas)\\b"},
                    {"finados", "\\b(?:(?:na|no|para\\s+o|pro|pra|em)\\s+)?(?:dia\\s+d(?:e|os)\\s+)?finados\\b"},
                    {"republica", "\\b(?:(?:na|no|para\\s+a|pra|pro|em)\\s+)?proclamacao\\s+da\\s+republica\\b"},
                    {"consciencia_negra", "\\b(?:(?:na|no|para\\s+a|pra|pro|em)\\s+)?(?:dia\\s+(?:da|de)\\s+)?(?:zumbi\\s+e\\s+da\\s+)?consciencia\\s+negra\\b"},
                    {"natal", "\\b(?:(?:na|no|para\\s+o|pro|pra|em)\\s+)?(?:dia\\s+de\\s+)?natal\\b"}
                };
                String namedHolAlt = "(vespera\\s+de\\s+natal|reveillon|vespera\\s+de\\s+ano[\\s-]+novo|ano[\\s-]+novo|carnaval|quarta(?:-feira)?\\s+de\\s+cinzas|sexta(?:-feira)?\\s+santa|paixao\\s+de\\s+cristo|pascoa|tiradentes|dia\\s+do\\s+trabalh(?:o|ador)|corpus\\s+christi|sao\\s+joao|festa\\s+junina|independencia(?:\\s+do\\s+brasil)?|nossa\\s+senhora\\s+aparecida|dia\\s+das\\s+criancas|finados|proclamacao\\s+da\\s+republica|consciencia\\s+negra|natal)";

                // "todo/toda <feriado>"
                if (res.recurrence == null) {
                    m = Pattern.compile("\\b(?:tod[ao]s?\\s+(?:os\\s+|as\\s+)?)\\s*" + namedHolAlt + "\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            String phrase = m.group(1);
                            for (String[] hr : namedHolidayRules) {
                                if (Pattern.compile(hr[1]).matcher(phrase).find()) {
                                    RecurrenceSpec rec = new RecurrenceSpec();
                                    rec.type = "yearly";
                                    rec.interval = 1;
                                    rec.holidayKey = hr[0];
                                    res.recurrence = rec;
                                    res.dueDate = DateUtils.nextNamedDate(hr[0], now);
                                    applyMask(mask, rs, re);
                                    res.highlights.add(new HighlightSpan(rs, re, "holiday"));
                                    break;
                                }
                            }
                        }
                    }
                }

                // 5a-exc. Recurrence exceptions (parsed before one-off dates)
                if (res.recurrence != null) {
                    String excVerb = "(?:menos|exceto|salvo|sem|nao\\s+(?:nos|nas|em|no|na)|tirando|fora|com\\s+excecao\\s+d[eao]s?|a\\s+nao\\s+ser)";
                    Matcher ehm = Pattern.compile(",?\\s*\\b" + excVerb + "\\s+(?:nos?\\s+|nas?\\s+|os?\\s+|as?\\s+|em\\s+|no\\s+|na\\s+)?feriados?(?:\\s+nacionais?)?\\b").matcher(clean);
                    while (ehm.find()) {
                        int rs = toRawStart(nt, ehm.start(), rawLen);
                        int re = toRawEnd(nt, ehm.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            res.recurrence.excludeHolidays = true;
                            applyMask(mask, rs, re);
                            res.highlights.add(new HighlightSpan(rs, re, "exception"));
                        }
                    }
                    Matcher enm = Pattern.compile(",?\\s*\\b" + excVerb + "\\s+(?:nos?\\s+|nas?\\s+|os?\\s+|as?\\s+|em\\s+|no\\s+|na\\s+)?" + namedHolAlt + "\\b").matcher(clean);
                    while (enm.find()) {
                        int rs = toRawStart(nt, enm.start(), rawLen);
                        int re = toRawEnd(nt, enm.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            String phrase = enm.group(1);
                            for (String[] hr : namedHolidayRules) {
                                if (Pattern.compile(hr[1]).matcher(phrase).find()) {
                                    String nd = DateUtils.nextNamedDate(hr[0], now);
                                    if (nd != null) {
                                        if (res.recurrence.excludedDates == null) res.recurrence.excludedDates = new ArrayList<>();
                                        if (!res.recurrence.excludedDates.contains(nd)) res.recurrence.excludedDates.add(nd);
                                        Collections.sort(res.recurrence.excludedDates);
                                        applyMask(mask, rs, re);
                                        res.highlights.add(new HighlightSpan(rs, re, "exception"));
                                    }
                                    break;
                                }
                            }
                        }
                    }
                    Matcher esm = Pattern.compile(",?\\s*\\b" + excVerb + "\\s+(?:no\\s+|na\\s+|em\\s+)?(?:dia\\s+)?(\\d{1,2})/(\\d{1,2})(?:/(\\d{2,4}))?\\b").matcher(clean);
                    while (esm.find()) {
                        int rs = toRawStart(nt, esm.start(), rawLen);
                        int re = toRawEnd(nt, esm.end(), rawLen);
                        int d = Integer.parseInt(esm.group(1));
                        int mo = Integer.parseInt(esm.group(2)) - 1;
                        if (!isMasked(mask, rs, re) && mo >= 0 && mo <= 11 && d >= 1 && d <= 31) {
                            String yStr = esm.group(3);
                            int y = now.get(Calendar.YEAR);
                            if (yStr != null && !yStr.isEmpty()) {
                                int py = Integer.parseInt(yStr);
                                y = py < 100 ? 2000 + py : py;
                            }
                            int maxD = DateUtils.daysInMonth(y, mo);
                            String cand = y + "-" + DateUtils.pad2(mo + 1) + "-" + DateUtils.pad2(Math.min(d, maxD));
                            if (yStr == null && cand.compareTo(today) < 0) {
                                int ny = y + 1;
                                cand = ny + "-" + DateUtils.pad2(mo + 1) + "-" + DateUtils.pad2(Math.min(d, DateUtils.daysInMonth(ny, mo)));
                            }
                            if (res.recurrence.excludedDates == null) res.recurrence.excludedDates = new ArrayList<>();
                            if (!res.recurrence.excludedDates.contains(cand)) res.recurrence.excludedDates.add(cand);
                            Collections.sort(res.recurrence.excludedDates);
                            applyMask(mask, rs, re);
                            res.highlights.add(new HighlightSpan(rs, re, "exception"));
                        }
                    }
                    Matcher ewm = Pattern.compile(",?\\s*\\b" + excVerb + "\\s+(?:n[ao]s?\\s+|os?\\s+|as?\\s+)?(" + wdPatList + "(?:\\s*(?:,|e)\\s*" + wdPatList + ")*)\\b").matcher(clean);
                    while (ewm.find()) {
                        int rs = toRawStart(nt, ewm.start(), rawLen);
                        int re = toRawEnd(nt, ewm.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            Matcher dm = Pattern.compile("\\b(" + wdPatList + ")\\b").matcher(ewm.group(1));
                            boolean found = false;
                            while (dm.find()) {
                                Integer dow = WEEKDAYS_MAP.get(dm.group(1));
                                if (dow != null) {
                                    if (res.recurrence.excludedWeekdays == null) res.recurrence.excludedWeekdays = new ArrayList<>();
                                    if (!res.recurrence.excludedWeekdays.contains(dow)) res.recurrence.excludedWeekdays.add(dow);
                                    found = true;
                                }
                            }
                            if (found) {
                                Collections.sort(res.recurrence.excludedWeekdays);
                                applyMask(mask, rs, re);
                                res.highlights.add(new HighlightSpan(rs, re, "exception"));
                            }
                        }
                    }
                }

                // 5b. One-off relative offsets: "daqui meia hora", "daqui uma hora e meia", "daqui 5 dias", "em 20 dias", "dentro de 2 horas"
                if (res.dueDate == null) {
                    m = Pattern.compile("\\b(?:daqui(?:\\s+(?:a|em))?|dentro\\s+de|dentre|em|apos)\\s+(?:(uma|1)\\s+hora\\s+e\\s+meia|(meia\\s+hora))\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            int mins = m.group(1) != null ? 90 : 30;
                            Calendar c = (Calendar) now.clone();
                            c.add(Calendar.MINUTE, mins);
                            res.dueDate = DateUtils.toDateStr(c);
                            res.dueTime = DateUtils.pad2(c.get(Calendar.HOUR_OF_DAY)) + ":" + DateUtils.pad2(c.get(Calendar.MINUTE));
                            applyMask(mask, rs, re);
                            res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                        }
                    }
                }

                if (res.dueDate == null) {
                    m = Pattern.compile("\\b(?:daqui(?:\\s+(?:a|em|ha))?|dentro\\s+de|dentre|em|apos)\\s+(" + numWordPat + ")\\s*(minutos?|mins?|horas?|hrs?|h|dias?|semanas?|sems?|quinzenas?|mes(?:es)?|anos?)\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            Integer nObj = parsePtNumber(m.group(1));
                            if (nObj != null && nObj >= 0) {
                                int n = nObj;
                                String unit = m.group(2);
                                Calendar c = (Calendar) now.clone();
                                if (unit.startsWith("min")) {
                                    c.add(Calendar.MINUTE, n);
                                    res.dueDate = DateUtils.toDateStr(c);
                                    res.dueTime = DateUtils.pad2(c.get(Calendar.HOUR_OF_DAY)) + ":" + DateUtils.pad2(c.get(Calendar.MINUTE));
                                } else if (unit.startsWith("hora") || unit.startsWith("hr") || unit.equals("h")) {
                                    c.add(Calendar.HOUR_OF_DAY, n);
                                    res.dueDate = DateUtils.toDateStr(c);
                                    res.dueTime = DateUtils.pad2(c.get(Calendar.HOUR_OF_DAY)) + ":" + DateUtils.pad2(c.get(Calendar.MINUTE));
                                } else if (unit.startsWith("dia")) {
                                    res.dueDate = DateUtils.addDays(today, n);
                                } else if (unit.startsWith("sem")) {
                                    res.dueDate = DateUtils.addDays(today, n * 7);
                                } else if (unit.startsWith("quinzena")) {
                                    res.dueDate = DateUtils.addDays(today, n * 15);
                                } else if (unit.startsWith("mes")) {
                                    res.dueDate = DateUtils.addMonths(today, n);
                                } else {
                                    res.dueDate = DateUtils.addYears(today, n);
                                }
                                applyMask(mask, rs, re);
                                res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                            }
                        }
                    }
                }

                // 5b-soon. "daqui a pouco", "logo mais", "mais tarde", "agora mesmo", "neste instante"
                if (res.dueDate == null) {
                    m = Pattern.compile("\\b(daqui\\s+a\\s+pouco|logo\\s+mais|mais\\s+tarde|agora\\s+mesmo|neste\\s+instante)\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            String tok = m.group(1);
                            int mins = (tok.contains("agora") || tok.contains("instante")) ? 0 : tok.contains("pouco") ? 30 : tok.contains("logo") ? 60 : 120;
                            Calendar c = (Calendar) now.clone();
                            c.add(Calendar.MINUTE, mins);
                            res.dueDate = DateUtils.toDateStr(c);
                            res.dueTime = DateUtils.pad2(c.get(Calendar.HOUR_OF_DAY)) + ":" + DateUtils.pad2(c.get(Calendar.MINUTE));
                            applyMask(mask, rs, re);
                            res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                        }
                    }
                }

                // 5c. Keywords ("hoje", "amanha", "depois de amanha", "esta noite", "proxima semana", etc.)
                if (res.dueDate == null) {
                    m = Pattern.compile("\\b(depois\\s+de\\s+amanha|apos\\s+amanha|no\\s+dia\\s+seguinte|amanha\\s+cedo|amanha|hoje\\s+cedo|hoje\\s+mesmo|ainda\\s+hoje|neste\\s+dia|nesse\\s+dia|hoje|esta\\s+noite|essa\\s+noite|nesta\\s+noite|nessa\\s+noite|esta\\s+tarde|essa\\s+tarde|nesta\\s+tarde|nessa\\s+tarde|esta\\s+manha|essa\\s+manha|nesta\\s+manha|esta\\s+madrugada|nesta\\s+madrugada|proxima\\s+semana|semana\\s+que\\s+vem|proximo\\s+mes|mes\\s+que\\s+vem|proximo\\s+ano|ano\\s+que\\s+vem)\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            String tok = m.group(1);
                            if (tok.startsWith("depois") || tok.startsWith("apos") || tok.contains("seguinte")) {
                                res.dueDate = DateUtils.addDays(today, 2);
                            } else if ("amanha".equals(tok) || "amanha cedo".equals(tok)) {
                                res.dueDate = DateUtils.addDays(today, 1);
                                if (tok.endsWith("cedo") && res.dueTime == null) res.dueTime = "08:00";
                            } else if ("hoje cedo".equals(tok)) {
                                res.dueDate = today;
                                if (res.dueTime == null) res.dueTime = "08:00";
                            } else if (tok.endsWith("noite")) {
                                res.dueDate = today;
                                if (res.dueTime == null) res.dueTime = "19:00";
                            } else if (tok.endsWith("tarde")) {
                                res.dueDate = today;
                                if (res.dueTime == null) res.dueTime = "14:00";
                            } else if (tok.endsWith("manha")) {
                                res.dueDate = today;
                                if (res.dueTime == null) res.dueTime = "09:00";
                            } else if (tok.endsWith("madrugada")) {
                                res.dueDate = today;
                                if (res.dueTime == null) res.dueTime = "06:00";
                            } else if (tok.contains("semana")) {
                                res.dueDate = DateUtils.addDays(today, 7);
                            } else if (tok.contains("mes")) {
                                Calendar c = Calendar.getInstance();
                                c.set(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, 1, 0, 0, 0);
                                res.dueDate = DateUtils.toDateStr(c);
                            } else if (tok.contains("ano")) {
                                res.dueDate = (now.get(Calendar.YEAR) + 1) + "-01-01";
                            } else {
                                res.dueDate = today;
                            }
                            applyMask(mask, rs, re);
                            res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                        }
                    }
                }

                // 5d. Period boundaries (one-off)
                if (res.dueDate == null) {
                    m = Pattern.compile("\\b(?:no\\s+|na\\s+|pro\\s+|pra\\s+)?(inicio|comeco|meio|metade|fim|final|ultimo\\s+dia|primeiro\\s+dia|virada)\\s+(da|de|do|desta|deste|dessa|desse|proxima|proximo)\\s+(semana|mes|ano)\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            String edge = m.group(1);
                            boolean isStart = "inicio".equals(edge) || "comeco".equals(edge) || edge.startsWith("primeiro");
                            boolean isMid = "meio".equals(edge) || "metade".equals(edge);
                            boolean isNext = m.group(2).startsWith("proxim");
                            String unit = m.group(3);
                            Calendar c = (Calendar) now.clone();
                            c.set(Calendar.HOUR_OF_DAY, 0);
                            c.set(Calendar.MINUTE, 0);
                            c.set(Calendar.SECOND, 0);
                            c.set(Calendar.MILLISECOND, 0);
                            if ("semana".equals(unit)) {
                                if (isNext) c.add(Calendar.DAY_OF_MONTH, 7);
                                int targetDow = isStart ? 1 : (isMid ? 3 : 5);
                                while (DateUtils.getDow(c) != targetDow) c.add(Calendar.DAY_OF_MONTH, 1);
                                res.dueDate = DateUtils.toDateStr(c);
                            } else if ("mes".equals(unit)) {
                                if (isNext) { c.set(Calendar.DAY_OF_MONTH, 1); c.add(Calendar.MONTH, 1); }
                                if (isStart) {
                                    if (c.get(Calendar.DAY_OF_MONTH) > 1 && !isNext) c.add(Calendar.MONTH, 1);
                                    c.set(Calendar.DAY_OF_MONTH, 1);
                                } else if (isMid) {
                                    if (c.get(Calendar.DAY_OF_MONTH) > 15 && !isNext) c.add(Calendar.MONTH, 1);
                                    c.set(Calendar.DAY_OF_MONTH, 15);
                                } else {
                                    c.set(Calendar.DAY_OF_MONTH, c.getActualMaximum(Calendar.DAY_OF_MONTH));
                                }
                                res.dueDate = DateUtils.toDateStr(c);
                            } else {
                                int y = c.get(Calendar.YEAR) + (isNext ? 1 : 0);
                                res.dueDate = y + (isStart ? "-01-01" : (isMid ? "-07-01" : "-12-31"));
                            }
                            applyMask(mask, rs, re);
                            res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                        }
                    }
                }

                // 5d-we. One-off weekend: "fim de semana", "esse fds", "proximo fds"
                if (res.dueDate == null) {
                    m = Pattern.compile("\\b(?:no\\s+|pro\\s+|pra\\s+|esse\\s+|este\\s+|nesse\\s+|neste\\s+|proximo\\s+)?(?:fim\\s+de\\s+semana|final\\s+de\\s+semana|fds)\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            int curDow = DateUtils.getDow(now);
                            int delta = (6 - curDow + 7) % 7;
                            if (m.group().contains("proximo") && delta < 7) delta += 7;
                            res.dueDate = DateUtils.addDays(today, delta);
                            applyMask(mask, rs, re);
                            res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                        }
                    }
                }

                // 5e-iso. Explicit ISO date: YYYY-MM-DD
                if (res.dueDate == null) {
                    m = Pattern.compile("\\b(\\d{4})-(\\d{2})-(\\d{2})\\b").matcher(clean);
                    if (m.find()) {
                        int y = Integer.parseInt(m.group(1));
                        int mo = Integer.parseInt(m.group(2)) - 1;
                        int d = Integer.parseInt(m.group(3));
                        if (mo >= 0 && mo <= 11 && d >= 1 && d <= DateUtils.daysInMonth(y, mo)) {
                            int rs = toRawStart(nt, m.start(), rawLen);
                            int re = toRawEnd(nt, m.end(), rawLen);
                            if (!isMasked(mask, rs, re)) {
                                res.dueDate = y + "-" + DateUtils.pad2(mo + 1) + "-" + DateUtils.pad2(d);
                                applyMask(mask, rs, re);
                                res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                            }
                        }
                    }
                }

                // 5e. Explicit date: DD/MM(/YYYY) or DD-MM(-YYYY)
                if (res.dueDate == null) {
                    m = Pattern.compile("\\b(?:no\\s+|na\\s+|para\\s+|dia\\s+)?(\\d{1,2})[/-](\\d{1,2})(?:[/-](\\d{2,4}))?\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            int d = Integer.parseInt(m.group(1));
                            int mo = Integer.parseInt(m.group(2)) - 1;
                            String yStr = m.group(3);
                            int y = now.get(Calendar.YEAR);
                            if (yStr != null && !yStr.isEmpty()) {
                                int parsedY = Integer.parseInt(yStr);
                                y = parsedY < 100 ? 2000 + parsedY : parsedY;
                            }
                            if (mo >= 0 && mo <= 11 && d >= 1 && d <= DateUtils.daysInMonth(y, mo)) {
                                String cand = y + "-" + DateUtils.pad2(mo + 1) + "-" + DateUtils.pad2(d);
                                if (yStr == null && cand.compareTo(today) < 0) {
                                    int ny = y + 1;
                                    if (d <= DateUtils.daysInMonth(ny, mo)) {
                                        cand = ny + "-" + DateUtils.pad2(mo + 1) + "-" + DateUtils.pad2(d);
                                    }
                                }
                                res.dueDate = cand;
                                applyMask(mask, rs, re);
                                res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                            }
                        }
                    }
                }

                if (res.dueDate == null) {
                    m = Pattern.compile("\\b(?:(?:no\\s+)?dia\\s+)?(\\d{1,2})\\s+de\\s+(janeiro|fevereiro|marco|abril|maio|junho|julho|agosto|setembro|outubro|novembro|dezembro|jan|fev|mar|abr|mai|jun|jul|ago|set|out|nov|dez)(?:\\s+de\\s+(\\d{4}))?\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            int d = Integer.parseInt(m.group(1));
                            Integer mo = MONTHS_MAP.get(m.group(2));
                            int y = m.group(3) != null ? Integer.parseInt(m.group(3)) : now.get(Calendar.YEAR);
                            if (mo != null && d >= 1 && d <= DateUtils.daysInMonth(y, mo)) {
                                String cand = y + "-" + DateUtils.pad2(mo + 1) + "-" + DateUtils.pad2(d);
                                if (m.group(3) == null && cand.compareTo(today) < 0) {
                                    cand = (y + 1) + "-" + DateUtils.pad2(mo + 1) + "-" + DateUtils.pad2(d);
                                }
                                res.dueDate = cand;
                                applyMask(mask, rs, re);
                                res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                            }
                        }
                    }
                }

                // 5e-hol. Named Brazilian holidays / commemorative dates
                if (res.dueDate == null) {
                    for (String[] hr : namedHolidayRules) {
                        Matcher hm = Pattern.compile(hr[1]).matcher(clean);
                        if (hm.find()) {
                            int rs = toRawStart(nt, hm.start(), rawLen);
                            int re = toRawEnd(nt, hm.end(), rawLen);
                            if (!isMasked(mask, rs, re)) {
                                String nd = DateUtils.nextNamedDate(hr[0], now);
                                if (nd != null) {
                                    res.dueDate = nd;
                                    applyMask(mask, rs, re);
                                    res.highlights.add(new HighlightSpan(rs, re, "holiday"));
                                    break;
                                }
                            }
                        }
                    }
                }

                // 5f. Weekday one-off: "sexta", "para segunda", "na proxima segunda", "2a-feira"
                if (res.dueDate == null) {
                    String wdPat = "(domingo|dom|segunda(?:-feira)?|2a-feira|seg|terca(?:-feira)?|3a-feira|ter|quarta(?:-feira)?|4a-feira|qua|quinta(?:-feira)?|5a-feira|qui|sexta(?:-feira)?|6a-feira|sex|sabado|sab)";
                    m = Pattern.compile("\\b(?:(para|pra|pro|na|no|essa|esse|nessa|nesse|nesta|neste|proxima|proximo)\\s+)?" + wdPat + "(?:\\s+(que\\s+vem|proxima|proximo))?\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            Integer targetDow = WEEKDAYS_MAP.get(m.group(2));
                            if (targetDow != null) {
                                int curDow = DateUtils.getDow(now);
                                int diff = (targetDow - curDow + 7) % 7;
                                boolean isNext = (m.group(1) != null && m.group(1).startsWith("proxim")) || m.group(3) != null;
                                if (diff == 0) diff = 7;
                                if (isNext && diff < 7) diff += 7;
                                res.dueDate = DateUtils.addDays(today, diff);
                                applyMask(mask, rs, re);
                                res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                            }
                        }
                    }
                }

                // 5g. Standalone "dia 15" / "dia 15 deste mes" / "dia 15 do proximo mes"
                if (res.dueDate == null) {
                    m = Pattern.compile("\\b(?:no\\s+)?dia\\s+(\\d{1,2})(?:\\s+d[eo]\\s+(deste|desse|proximo|mes\\s+que\\s+vem)(?:\\s+mes)?)?\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        int d = Integer.parseInt(m.group(1));
                        if (!isMasked(mask, rs, re) && d >= 1 && d <= 31) {
                            Calendar c = (Calendar) now.clone();
                            String mod = m.group(2) != null ? m.group(2) : "";
                            if (mod.startsWith("prox") || mod.contains("que vem")) {
                                c.set(Calendar.DAY_OF_MONTH, 1);
                                c.add(Calendar.MONTH, 1);
                            } else if (mod.isEmpty() && c.get(Calendar.DAY_OF_MONTH) > d) {
                                c.set(Calendar.DAY_OF_MONTH, 1);
                                c.add(Calendar.MONTH, 1);
                            }
                            int maxD = c.getActualMaximum(Calendar.DAY_OF_MONTH);
                            c.set(Calendar.DAY_OF_MONTH, Math.min(d, maxD));
                            res.dueDate = DateUtils.toDateStr(c);
                            applyMask(mask, rs, re);
                            res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                        }
                    }
                }

                // 5h. Time extraction (14h30, 14:30, 9h, as 18 horas, as 10 e meia, as 10 e 20, meio-dia e meia, em ponto)
                int parsedHour = -1;
                int parsedMin = -1;
                int timeSpanEndNorm = -1;
                if (res.dueTime == null) {
                    m = Pattern.compile("\\b(?:(?:as|para\\s+as|pra\\s+as|ao)\\s+)?(?:(\\d{1,2})\\s*(?:h|:)\\s*(\\d{2})?(?:\\s*(?:hrs?|hs|horas?))?|(\\d{1,2})\\s+horas?(?:\\s+(?:e\\s+(\\d{1,2})(?:\\s+minutos?)?|em\\s+ponto))?|(\\d{1,2})\\s+e\\s+(meia)|(meio-dia|meio\\s+dia|meia-noite|meia\\s+noite)(?:\\s+e\\s+(meia))?)\\b").matcher(clean);
                    while (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (isMasked(mask, rs, re)) continue;
                        if (m.group(7) != null) {
                            parsedHour = m.group(7).contains("noite") ? 0 : 12;
                            parsedMin = m.group(8) != null ? 30 : 0;
                        } else if (m.group(5) != null) {
                            Integer h = parsePtHour(m.group(5));
                            parsedHour = h != null ? h : -1;
                            parsedMin = 30;
                        } else if (m.group(1) != null) {
                            Integer h = parsePtHour(m.group(1));
                            Integer min = m.group(2) != null ? parsePtMin(m.group(2)) : 0;
                            parsedHour = h != null && min != null ? h : -1;
                            parsedMin = min != null ? min : -1;
                        } else if (m.group(3) != null) {
                            Integer h = parsePtHour(m.group(3));
                            Integer min = m.group(4) != null ? parsePtMin(m.group(4)) : 0;
                            parsedHour = h != null && min != null ? h : -1;
                            parsedMin = min != null ? min : -1;
                        }
                        if (parsedHour >= 0 && parsedHour <= 23 && parsedMin >= 0 && parsedMin <= 59) {
                            timeSpanEndNorm = m.end();
                            applyMask(mask, rs, re);
                            res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                            break;
                        } else {
                            parsedHour = -1;
                            parsedMin = -1;
                        }
                    }
                } else {
                    parsedHour = Integer.parseInt(res.dueTime.substring(0, 2));
                    parsedMin = Integer.parseInt(res.dueTime.substring(3, 5));
                }

                if (parsedHour < 0) {
                    m = Pattern.compile("\\b(?:as|para\\s+as|pra\\s+as)\\s+(\\d{1,2})\\s+e\\s+(\\d{2})\\b").matcher(clean);
                    if (m.find()) {
                        int rs = toRawStart(nt, m.start(), rawLen);
                        int re = toRawEnd(nt, m.end(), rawLen);
                        if (!isMasked(mask, rs, re)) {
                            Integer h = parsePtHour(m.group(1));
                            Integer min = parsePtMin(m.group(2));
                            if (h != null && min != null) {
                                parsedHour = h;
                                parsedMin = min;
                                timeSpanEndNorm = m.end();
                                applyMask(mask, rs, re);
                                res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                            }
                        }
                    }
                }

                // Time-of-day modifier ("da manha", "no almoco", "fim da tarde", "fim da noite", "cedo")
                Matcher pm = Pattern.compile("\\b(?:(?:(da|de|pela|a|na\\s+hora\\s+do|no\\s+fim\\s+da|no\\s+final\\s+da|fim\\s+da|final\\s+da|no)\\s+)(manha|tarde|noite|madrugada|almoco)|(cedo|bem\\s+cedo))\\b").matcher(clean);
                while (pm.find()) {
                    int rs = toRawStart(nt, pm.start(), rawLen);
                    int re = toRawEnd(nt, pm.end(), rawLen);
                    if (isMasked(mask, rs, re)) continue;
                    if (pm.group(3) != null) {
                        if (parsedHour < 0 && (res.dueDate != null || res.recurrence != null)) {
                            parsedHour = 8; parsedMin = 0;
                            applyMask(mask, rs, re);
                            res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                            break;
                        }
                        continue;
                    }
                    String prep = pm.group(1) != null ? pm.group(1) : "";
                    String per = pm.group(2);
                    boolean closeAfterTime = timeSpanEndNorm >= 0 && pm.start() >= timeSpanEndNorm && pm.start() <= timeSpanEndNorm + 4;
                    if (parsedHour >= 0 && closeAfterTime) {
                        if (("tarde".equals(per) || "noite".equals(per)) && parsedHour >= 1 && parsedHour <= 11) parsedHour += 12;
                        else if ("madrugada".equals(per) && parsedHour == 12) parsedHour = 0;
                        applyMask(mask, rs, re);
                        res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                        break;
                    } else if (parsedHour < 0) {
                        if ("almoco".equals(per)) { parsedHour = 12; parsedMin = 0; }
                        else if ("tarde".equals(per) && (prep.contains("fim") || prep.contains("final"))) { parsedHour = 17; parsedMin = 0; }
                        else if ("noite".equals(per) && (prep.contains("fim") || prep.contains("final"))) { parsedHour = 22; parsedMin = 0; }
                        else if ("manha".equals(per)) { parsedHour = 9; parsedMin = 0; }
                        else if ("tarde".equals(per)) { parsedHour = 14; parsedMin = 0; }
                        else if ("noite".equals(per)) { parsedHour = 19; parsedMin = 0; }
                        else { parsedHour = 6; parsedMin = 0; }
                        applyMask(mask, rs, re);
                        res.highlights.add(new HighlightSpan(rs, re, "schedule"));
                        break;
                    }
                }

                if (parsedHour >= 0) {
                    res.dueTime = DateUtils.pad2(parsedHour) + ":" + DateUtils.pad2(parsedMin);
                }

                if (res.dueTime != null && res.dueDate == null) {
                    res.dueDate = today;
                }

                if (res.recurrence != null && res.dueDate != null && DateUtils.isDateExcluded(res.dueDate, res.recurrence)) {
                    res.dueDate = DateUtils.nextOccurrenceDate(res.dueDate, res.recurrence);
                }

                if (res.dueDate != null || res.dueTime != null || res.recurrence != null) {
                    res.hasSchedule = true;
                }
            }

            // Build cleanTitle keeping schedule/holiday/exception phrases (stripping only metadata tokens & steps)
            StringBuilder titleBuilder = new StringBuilder();
            for (int i = 0; i < rawLen; i++) {
                titleBuilder.append(metaMask[i] ? ' ' : input.charAt(i));
            }
            String cleaned = titleBuilder.toString().replaceAll("\\s{2,}", " ").trim();
            cleaned = cleaned.replaceAll("^[\\s,;:-]+|[\\s,;:-]+$", "").trim();
            res.cleanTitle = cleaned;

            Collections.sort(res.highlights, Comparator.comparingInt(h -> h.start));
            return res;
        }

        private static void addUniqueTag(List<String> list, String name) {
            String targetNorm = normalizeText(name);
            for (String existing : list) {
                if (normalizeText(existing).equals(targetNorm)) return;
            }
            list.add(name);
        }
    }

    static final class ConflictMatch {
        final TaskItem task;
        final String reason; // "same_time", "close_time", "similar_title"
        final String detail;
        final int score;

        ConflictMatch(TaskItem task, String reason, String detail, int score) {
            this.task = task;
            this.reason = reason;
            this.detail = detail;
            this.score = score;
        }
    }

    static final class ConflictDetector {
        private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
            "a", "o", "as", "os", "de", "da", "do", "das", "dos", "e", "em", "na", "no",
            "nas", "nos", "para", "pra", "com", "sem", "por", "um", "uma", "uns", "umas",
            "ao", "aos", "que", "se", "ou"
        ));

        private static String normTitle(String s) {
            return normalizeText(s).replaceAll("[^a-z0-9\\s]", " ").replaceAll("\\s+", " ").trim();
        }

        private static Set<String> tokenize(String s) {
            Set<String> out = new HashSet<>();
            for (String p : normTitle(s).split(" ")) {
                if (p.length() >= 2 && !STOP_WORDS.contains(p)) {
                    out.add(p);
                }
            }
            return out;
        }

        private static int levenshtein(String a, String b) {
            int n = a.length(), m = b.length();
            if (n == 0) return m;
            if (m == 0) return n;
            int[] prev = new int[m + 1];
            int[] curr = new int[m + 1];
            for (int j = 0; j <= m; j++) prev[j] = j;
            for (int i = 1; i <= n; i++) {
                curr[0] = i;
                for (int j = 1; j <= m; j++) {
                    int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                    curr[j] = Math.min(Math.min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
                }
                int[] tmp = prev;
                prev = curr;
                curr = tmp;
            }
            return prev[m];
        }

        private static int toMinutes(String timeStr) {
            if (timeStr == null || !timeStr.matches("\\d{2}:\\d{2}")) return -1;
            return Integer.parseInt(timeStr.substring(0, 2)) * 60 + Integer.parseInt(timeStr.substring(3, 5));
        }

        static List<ConflictMatch> detect(TaskItem candidate, List<TaskItem> allTasks, String excludeId) {
            List<ConflictMatch> matches = new ArrayList<>();
            if (candidate == null || candidate.title == null || candidate.title.trim().isEmpty()) return matches;
            String candNorm = normTitle(candidate.title);
            Set<String> candTokens = tokenize(candidate.title);
            int candMin = toMinutes(candidate.dueTime);

            for (TaskItem existing : allTasks) {
                if (existing == null || existing.completed || existing.deletedAt != null || existing.isDraft) continue;
                if (excludeId != null && excludeId.equals(existing.id)) continue;

                // Time check
                if (candidate.dueDate != null && candidate.dueDate.equals(existing.dueDate) && candMin >= 0) {
                    int exMin = toMinutes(existing.dueTime);
                    if (exMin >= 0) {
                        int diff = Math.abs(candMin - exMin);
                        if (diff == 0) {
                            matches.add(new ConflictMatch(existing, "same_time",
                                "Mesmo dia e horário (" + DateUtils.formatDateLabel(existing.dueDate, existing.dueTime) + ")", 100));
                            continue;
                        } else if (diff < 10) {
                            matches.add(new ConflictMatch(existing, "close_time",
                                "Horário muito próximo (" + existing.dueTime + ", " + diff + " min)", 85));
                            continue;
                        }
                    }
                }

                // Title similarity check
                String exNorm = normTitle(existing.title);
                if (candNorm.isEmpty() || exNorm.isEmpty()) continue;

                boolean similar = false;
                String simDetail = "Título semelhante";
                int score = 0;

                if (candNorm.equals(exNorm)) {
                    similar = true;
                    simDetail = "Título idêntico já cadastrado";
                    score = 95;
                } else {
                    Set<String> exTokens = tokenize(existing.title);
                    if (candTokens.size() >= 2 && exTokens.size() >= 2) {
                        int inter = 0;
                        for (String t : candTokens) if (exTokens.contains(t)) inter++;
                        int union = candTokens.size() + exTokens.size() - inter;
                        double jaccard = union > 0 ? (double) inter / union : 0;
                        if (jaccard >= 0.6) {
                            similar = true;
                            simDetail = "Assunto muito parecido";
                            score = 80;
                        }
                    }
                    if (!similar) {
                        int minLen = Math.min(candNorm.length(), exNorm.length());
                        int maxLen = Math.max(candNorm.length(), exNorm.length());
                        if (minLen >= 8 && (candNorm.contains(exNorm) || exNorm.contains(candNorm))) {
                            if ((double) minLen / maxLen >= 0.45) {
                                similar = true;
                                simDetail = "Tarefa parecida encontrada";
                                score = 75;
                            }
                        } else if (minLen >= 5 && maxLen <= 80 && ((double) minLen / maxLen >= 0.55)) {
                            int dist = levenshtein(candNorm, exNorm);
                            double sim = 1.0 - ((double) dist / maxLen);
                            if (sim >= 0.78) {
                                similar = true;
                                simDetail = "Nome muito próximo";
                                score = 72;
                            }
                        }
                    }
                }

                if (similar) {
                    matches.add(new ConflictMatch(existing, "similar_title", simDetail, score));
                }
            }

            Collections.sort(matches, (a, b) -> Integer.compare(b.score, a.score));
            if (matches.size() > 4) {
                return new ArrayList<>(matches.subList(0, 4));
            }
            return matches;
        }
    }

    static final class SearchEngine {
        static List<TaskItem> search(String query, List<TaskItem> tasks, List<TagItem> tags) {
            String normQ = normalizeText(query);
            if (normQ.isEmpty()) return Collections.emptyList();
            String[] tokens = normQ.split("\\s+");

            Map<String, String> tagNames = new HashMap<>();
            for (TagItem t : tags) tagNames.put(t.id, t.name);

            Calendar now = Calendar.getInstance();
            List<TaskItem> out = new ArrayList<>();
            for (TaskItem task : tasks) {
                StringBuilder hay = new StringBuilder();
                hay.append(task.title).append(' ').append(task.details).append(' ');
                for (StepItem s : task.steps) hay.append(s.title).append(' ');
                for (String tid : task.tags) {
                    String tn = tagNames.get(tid);
                    if (tn != null) hay.append('#').append(tn).append(' ').append(tn).append(' ');
                }
                if (task.dueDate != null) {
                    hay.append(task.dueDate).append(' ')
                        .append(DateUtils.formatDateLabel(task.dueDate, task.dueTime)).append(' ')
                        .append(DateUtils.formatDateFull(task.dueDate)).append(' ');
                    DateUtils.HolidayInfo hi = DateUtils.getHolidayInfo(task.dueDate);
                    if (hi != null) hay.append("feriado ").append(hi.name).append(' ');
                    if (task.dueDate.endsWith("-12-31")) hay.append("reveillon vespera de ano novo ");
                }
                if ("high".equals(task.priority)) hay.append("alta urgente :3 ");
                else if ("medium".equals(task.priority)) hay.append("media :2 ");
                else hay.append("baixa :1 ");

                if (task.completed) hay.append("concluida arquivada ");
                if (task.isDraft) hay.append("rascunho ");
                if (task.deletedAt != null) hay.append("lixeira ");
                if (task.recurrence != null) {
                    String rl = DateUtils.getRecurrenceLabel(task.recurrence);
                    if (rl != null) hay.append("recorrente ").append(rl).append(' ');
                    if (task.recurrence.excludeHolidays) hay.append("exceto feriados sem feriados menos feriados ");
                    if (task.recurrence.holidayKey != null && !task.recurrence.holidayKey.isEmpty()) {
                        hay.append("feriado ").append(DateUtils.getNamedDateLabel(task.recurrence.holidayKey)).append(' ');
                    }
                }
                if (DateUtils.isTaskOverdue(task, now)) hay.append("atrasada ");

                String hayNorm = normalizeText(hay.toString());
                boolean allMatch = true;
                for (String tok : tokens) {
                    if (!tok.isEmpty() && !hayNorm.contains(tok)) {
                        allMatch = false;
                        break;
                    }
                }
                if (allMatch) out.add(task);
            }
            return out;
        }
    }

    static final class CategoryCounts {
        int today = 0;
        int overdue = 0;
        int scheduled = 0;
        int drafts = 0;
        int recurring = 0;
        int archived = 0;
        int trash = 0;
    }

    static final class DailyProgress {
        int completed = 0;
        int pending = 0;
        int total = 0;
        int percent = 0;
    }

    static final class ImportResult {
        final int importedCount;
        final int skippedCount;

        ImportResult(int importedCount, int skippedCount) {
            this.importedCount = importedCount;
            this.skippedCount = skippedCount;
        }
    }

    static final class TaskStore {
        private static TaskStore instance;
        final List<TaskItem> tasks = new ArrayList<>();
        final List<TagItem> tags = new ArrayList<>();
        String themeMode = "auto";
        String themeName = "monokai_pro";
        boolean notificationsEnabled = false;
        boolean welcomeSeen = false;
        long lastOverdueNotifyAt = 0L;
        long nextOverdueAlarmAt = 0L;
        final Set<String> notifiedDueKeys = new HashSet<>();

        static synchronized TaskStore get(Context ctx) {
            if (instance == null) {
                instance = new TaskStore();
                instance.load(ctx.getApplicationContext());
            }
            return instance;
        }

        private TaskStore() {}

        void load(Context ctx) {
            synchronized (DATA_LOCK) {
                SharedPreferences prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                themeMode = prefs.getString("theme_mode", "auto");
                themeName = ThemePalette.normalizeThemeId(prefs.getString("theme_name", "monokai_pro"));
                notificationsEnabled = prefs.getBoolean("notifications_enabled", false);
                welcomeSeen = prefs.getBoolean("welcome_seen", false);
                lastOverdueNotifyAt = prefs.getLong("last_overdue_at", 0L);
                notifiedDueKeys.clear();
                Set<String> savedKeys = prefs.getStringSet("notified_due_keys", null);
                if (savedKeys != null) notifiedDueKeys.addAll(savedKeys);

                tasks.clear();
                tags.clear();
                File f = new File(ctx.getFilesDir(), DATA_FILE_NAME);
                if (f.exists()) {
                    try (FileInputStream fis = new FileInputStream(f);
                         BufferedReader br = new BufferedReader(new InputStreamReader(fis, StandardCharsets.UTF_8))) {
                        StringBuilder sb = new StringBuilder();
                        String line;
                        while ((line = br.readLine()) != null) sb.append(line).append('\n');
                        JSONObject root = new JSONObject(sb.toString());
                        parseStoreJson(root, tasks, tags);
                    } catch (Exception ignored) {}
                }
                purgeExpiredTrashInternal();
            }
        }

        private static void parseStoreJson(JSONObject root, List<TaskItem> outTasks, List<TagItem> outTags) {
            JSONArray tagArr = root.optJSONArray("tags");
            if (tagArr != null) {
                for (int i = 0; i < tagArr.length(); i++) {
                    JSONObject obj = tagArr.optJSONObject(i);
                    if (obj == null) continue;
                    String id = obj.optString("id", uid("tag"));
                    String name = obj.optString("name", "").trim();
                    if (name.isEmpty()) continue;
                    long ca = obj.optLong("createdAt", System.currentTimeMillis());
                    outTags.add(new TagItem(id, name, ca));
                }
            }
            JSONArray taskArr = root.optJSONArray("tasks");
            if (taskArr != null) {
                for (int i = 0; i < taskArr.length(); i++) {
                    TaskItem t = taskFromJson(taskArr.optJSONObject(i));
                    if (t != null) outTasks.add(t);
                }
            }
        }

        private static TaskItem taskFromJson(JSONObject obj) {
            if (obj == null) return null;
            String title = obj.optString("title", "").trim();
            if (title.isEmpty()) return null;
            TaskItem t = new TaskItem();
            t.id = obj.optString("id", uid("task"));
            t.title = title;
            t.details = obj.optString("details", "");
            String dd = obj.isNull("dueDate") ? null : obj.optString("dueDate", null);
            t.dueDate = (dd != null && !dd.trim().isEmpty()) ? dd.trim() : null;
            String dt = obj.isNull("dueTime") ? null : obj.optString("dueTime", null);
            t.dueTime = (dt != null && !dt.trim().isEmpty()) ? dt.trim() : null;
            String p = obj.optString("priority", "low");
            t.priority = ("high".equals(p) || "medium".equals(p) || "low".equals(p)) ? p : "low";
            JSONArray tg = obj.optJSONArray("tags");
            if (tg != null) {
                for (int j = 0; j < tg.length(); j++) {
                    String tid = tg.optString(j, "");
                    if (!tid.isEmpty() && !t.tags.contains(tid)) t.tags.add(tid);
                }
            }
            JSONArray st = obj.optJSONArray("steps");
            if (st != null) {
                for (int j = 0; j < st.length(); j++) {
                    JSONObject so = st.optJSONObject(j);
                    if (so == null) continue;
                    String stTitle = so.optString("title", "").trim();
                    if (stTitle.isEmpty()) continue;
                    t.steps.add(new StepItem(so.optString("id", uid("step")), stTitle, so.optBoolean("completed", false)));
                }
            }
            if (obj.has("recurrence") && !obj.isNull("recurrence")) {
                t.recurrence = RecurrenceSpec.fromJson(obj.optJSONObject("recurrence"));
            }
            t.isDraft = obj.optBoolean("isDraft", false);
            t.completed = obj.optBoolean("completed", false);
            t.completedAt = obj.isNull("completedAt") ? null : obj.optLong("completedAt");
            t.createdAt = obj.optLong("createdAt", System.currentTimeMillis());
            t.updatedAt = obj.optLong("updatedAt", t.createdAt);
            t.deletedAt = obj.isNull("deletedAt") ? null : obj.optLong("deletedAt");
            String odd = obj.isNull("originalDueDate") ? null : obj.optString("originalDueDate", null);
            t.originalDueDate = (odd != null && !odd.trim().isEmpty()) ? odd.trim() : null;
            t.overdueCount = Math.max(0, obj.optInt("overdueCount", 0));
            return t;
        }

        void saveData(Context ctx) {
            synchronized (DATA_LOCK) {
                try {
                    JSONObject root = new JSONObject();
                    root.put("version", 3);
                    JSONArray tagArr = new JSONArray();
                    for (TagItem tg : tags) tagArr.put(tg.toJson());
                    root.put("tags", tagArr);
                    JSONArray taskArr = new JSONArray();
                    for (TaskItem tk : tasks) taskArr.put(tk.toJson());
                    root.put("tasks", taskArr);

                    File tmp = new File(ctx.getFilesDir(), DATA_FILE_NAME + ".tmp");
                    File dst = new File(ctx.getFilesDir(), DATA_FILE_NAME);
                    try (FileOutputStream fos = new FileOutputStream(tmp)) {
                        fos.write(root.toString().getBytes(StandardCharsets.UTF_8));
                        fos.getFD().sync();
                    }
                    if (!tmp.renameTo(dst)) {
                        try (FileOutputStream fos = new FileOutputStream(dst)) {
                            fos.write(root.toString().getBytes(StandardCharsets.UTF_8));
                        }
                    }
                    try {
                        BackupManager.dataChanged(ctx.getPackageName());
                    } catch (Exception ignored) {}
                } catch (Exception ignored) {}
            }
            NotificationScheduler.rescheduleAll(ctx);
            WidgetHelper.updateAllWidgets(ctx);
        }

        void savePrefs(Context ctx) {
            synchronized (DATA_LOCK) {
                SharedPreferences prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                prefs.edit()
                    .putString("theme_mode", themeMode)
                    .putString("theme_name", themeName)
                    .putBoolean("notifications_enabled", notificationsEnabled)
                    .putBoolean("welcome_seen", welcomeSeen)
                    .putLong("last_overdue_at", lastOverdueNotifyAt)
                    .putStringSet("notified_due_keys", new HashSet<>(notifiedDueKeys))
                    .apply();
                try {
                    BackupManager.dataChanged(ctx.getPackageName());
                } catch (Exception ignored) {}
            }
        }

        void setThemeMode(Context ctx, String mode) {
            synchronized (DATA_LOCK) {
                themeMode = mode;
            }
            savePrefs(ctx);
            WidgetHelper.updateAllWidgets(ctx);
        }

        void setThemeName(Context ctx, String name) {
            synchronized (DATA_LOCK) {
                themeName = ThemePalette.normalizeThemeId(name);
            }
            savePrefs(ctx);
            WidgetHelper.updateAllWidgets(ctx);
        }

        void setNotificationsEnabled(Context ctx, boolean enabled) {
            synchronized (DATA_LOCK) {
                notificationsEnabled = enabled;
            }
            savePrefs(ctx);
            NotificationScheduler.rescheduleAll(ctx);
        }

        void markWelcomeSeen(Context ctx) {
            synchronized (DATA_LOCK) {
                welcomeSeen = true;
            }
            savePrefs(ctx);
        }

        private boolean purgeExpiredTrashInternal() {
            long cutoff = System.currentTimeMillis() - TRASH_RETENTION_MS;
            boolean removed = false;
            for (int i = tasks.size() - 1; i >= 0; i--) {
                TaskItem t = tasks.get(i);
                if (t.deletedAt != null && t.deletedAt <= cutoff) {
                    tasks.remove(i);
                    removed = true;
                }
            }
            return removed;
        }

        void purgeExpiredTrash(Context ctx) {
            boolean changed;
            synchronized (DATA_LOCK) {
                changed = purgeExpiredTrashInternal();
            }
            if (changed) saveData(ctx);
        }

        TaskItem getTaskById(String id) {
            if (id == null) return null;
            synchronized (DATA_LOCK) {
                for (TaskItem t : tasks) {
                    if (id.equals(t.id)) return t;
                }
                return null;
            }
        }

        TagItem getTagById(String id) {
            if (id == null) return null;
            synchronized (DATA_LOCK) {
                for (TagItem t : tags) {
                    if (id.equals(t.id)) return t;
                }
                return null;
            }
        }

        TagItem ensureTag(Context ctx, String name) {
            String clean = name != null ? name.trim().replaceFirst("^#+", "") : "";
            if (clean.isEmpty()) return null;
            String norm = normalizeText(clean);
            synchronized (DATA_LOCK) {
                for (TagItem t : tags) {
                    if (normalizeText(t.name).equals(norm)) return t;
                }
                TagItem created = new TagItem(uid("tag"), clean, System.currentTimeMillis());
                tags.add(created);
                saveData(ctx);
                return created;
            }
        }

        int getTagUsageCount(String tagId) {
            int count = 0;
            synchronized (DATA_LOCK) {
                for (TaskItem t : tasks) {
                    if (t.deletedAt == null && t.tags.contains(tagId)) count++;
                }
            }
            return count;
        }

        int renameTag(Context ctx, String tagId, String newName) {
            String clean = newName != null ? newName.trim().replaceFirst("^#+", "") : "";
            if (clean.isEmpty()) return -1;
            String norm = normalizeText(clean);
            synchronized (DATA_LOCK) {
                for (TagItem t : tags) {
                    if (!t.id.equals(tagId) && normalizeText(t.name).equals(norm)) return 0;
                }
                for (TagItem t : tags) {
                    if (t.id.equals(tagId)) {
                        t.name = clean;
                        saveData(ctx);
                        return 1;
                    }
                }
                return -1;
            }
        }

        void deleteTag(Context ctx, String tagId) {
            synchronized (DATA_LOCK) {
                for (int i = tags.size() - 1; i >= 0; i--) {
                    if (tags.get(i).id.equals(tagId)) tags.remove(i);
                }
                for (TaskItem t : tasks) {
                    t.tags.remove(tagId);
                }
            }
            saveData(ctx);
        }

        TaskItem addTask(Context ctx, TaskItem task) {
            long now = System.currentTimeMillis();
            if (task.id == null || task.id.isEmpty()) task.id = uid("task");
            task.createdAt = now;
            task.updatedAt = now;
            synchronized (DATA_LOCK) {
                tasks.add(0, task);
            }
            saveData(ctx);
            return task;
        }

        void updateTask(Context ctx, TaskItem updated) {
            updated.updatedAt = System.currentTimeMillis();
            synchronized (DATA_LOCK) {
                for (int i = 0; i < tasks.size(); i++) {
                    if (tasks.get(i).id.equals(updated.id)) {
                        tasks.set(i, updated);
                        break;
                    }
                }
            }
            saveData(ctx);
        }

        void softDeleteTask(Context ctx, String taskId) {
            synchronized (DATA_LOCK) {
                TaskItem t = getTaskById(taskId);
                if (t == null) return;
                t.deletedAt = System.currentTimeMillis();
                t.updatedAt = t.deletedAt;
            }
            saveData(ctx);
        }

        void restoreTask(Context ctx, String taskId) {
            synchronized (DATA_LOCK) {
                TaskItem t = getTaskById(taskId);
                if (t == null) return;
                t.deletedAt = null;
                t.updatedAt = System.currentTimeMillis();
            }
            saveData(ctx);
        }

        void permanentlyDeleteTask(Context ctx, String taskId) {
            synchronized (DATA_LOCK) {
                for (int i = tasks.size() - 1; i >= 0; i--) {
                    if (tasks.get(i).id.equals(taskId)) {
                        tasks.remove(i);
                    }
                }
            }
            saveData(ctx);
        }

        void emptyTrash(Context ctx) {
            synchronized (DATA_LOCK) {
                for (int i = tasks.size() - 1; i >= 0; i--) {
                    if (tasks.get(i).deletedAt != null) tasks.remove(i);
                }
            }
            saveData(ctx);
        }

        // Returns a snapshot before toggle so caller can support Undo!
        TaskItem toggleComplete(Context ctx, String taskId) {
            return toggleComplete(ctx, taskId, false);
        }

        TaskItem toggleComplete(Context ctx, String taskId, boolean completeRemainingSteps) {
            TaskItem beforeSnapshot = null;
            synchronized (DATA_LOCK) {
                TaskItem t = getTaskById(taskId);
                if (t == null) return null;
                beforeSnapshot = t.copy();

                long nowMs = System.currentTimeMillis();
                if (!t.completed) {
                    if (t.recurrence != null && t.recurrence.type != null && !t.recurrence.type.isEmpty()) {
                        String curDate = t.dueDate != null ? t.dueDate : DateUtils.todayStr();
                        String nextDate = DateUtils.nextOccurrenceDate(curDate, t.recurrence);
                        t.dueDate = nextDate;
                        t.completed = false;
                        t.completedAt = null;
                        t.overdueCount = 0;
                        t.isDraft = false;
                        for (StepItem s : t.steps) s.completed = false;
                        t.updatedAt = nowMs;
                    } else {
                        if (completeRemainingSteps) {
                            for (StepItem s : t.steps) s.completed = true;
                        }
                        t.completed = true;
                        t.completedAt = nowMs;
                        t.isDraft = false;
                        t.updatedAt = nowMs;
                    }
                } else {
                    t.completed = false;
                    t.completedAt = null;
                    t.updatedAt = nowMs;
                }
            }
            saveData(ctx);
            return beforeSnapshot;
        }

        void restoreSnapshot(Context ctx, TaskItem snapshot) {
            if (snapshot == null) return;
            synchronized (DATA_LOCK) {
                for (int i = 0; i < tasks.size(); i++) {
                    if (tasks.get(i).id.equals(snapshot.id)) {
                        tasks.set(i, snapshot.copy());
                        saveData(ctx);
                        return;
                    }
                }
                tasks.add(0, snapshot.copy());
            }
            saveData(ctx);
        }

        void archiveTask(Context ctx, String taskId) {
            archiveTask(ctx, taskId, false);
        }

        void archiveTask(Context ctx, String taskId, boolean completeRemainingSteps) {
            synchronized (DATA_LOCK) {
                TaskItem t = getTaskById(taskId);
                if (t == null) return;
                if (completeRemainingSteps) {
                    for (StepItem s : t.steps) s.completed = true;
                }
                t.completed = true;
                t.completedAt = System.currentTimeMillis();
                t.deletedAt = null;
                t.isDraft = false;
                t.updatedAt = System.currentTimeMillis();
            }
            saveData(ctx);
        }

        void toggleStep(Context ctx, String taskId, String stepId) {
            synchronized (DATA_LOCK) {
                TaskItem t = getTaskById(taskId);
                if (t == null) return;
                for (StepItem s : t.steps) {
                    if (s.id.equals(stepId)) {
                        s.completed = !s.completed;
                        break;
                    }
                }
                t.updatedAt = System.currentTimeMillis();
            }
            saveData(ctx);
        }

        private int priorityRank(String p) {
            if ("high".equals(p)) return 0;
            if ("medium".equals(p)) return 1;
            return 2;
        }

        private void sortTasks(List<TaskItem> list, boolean overdueFirst) {
            final Calendar now = Calendar.getInstance();
            Collections.sort(list, (a, b) -> {
                if (overdueFirst) {
                    boolean oa = !a.isProjectedOccurrence && DateUtils.isTaskOverdue(a, now);
                    boolean ob = !b.isProjectedOccurrence && DateUtils.isTaskOverdue(b, now);
                    if (oa != ob) return oa ? -1 : 1;
                }
                int pa = priorityRank(a.priority);
                int pb = priorityRank(b.priority);
                if (pa != pb) return Integer.compare(pa, pb);
                String da = a.dueDate != null ? a.dueDate : "9999-12-31";
                String db = b.dueDate != null ? b.dueDate : "9999-12-31";
                int dc = da.compareTo(db);
                if (dc != 0) return dc;
                String ta = a.dueTime != null ? a.dueTime : "99:99";
                String tb = b.dueTime != null ? b.dueTime : "99:99";
                int tc = ta.compareTo(tb);
                if (tc != 0) return tc;
                return Long.compare(b.createdAt, a.createdAt);
            });
        }

        List<TaskItem> getTasksForCategory(String category, String tagFilterId) {
            String today = DateUtils.todayStr();
            Calendar now = Calendar.getInstance();
            List<TaskItem> out = new ArrayList<>();
            synchronized (DATA_LOCK) {
                for (TaskItem t : tasks) {
                    if (tagFilterId != null && !t.tags.contains(tagFilterId)) continue;
                    boolean match = false;
                    switch (category) {
                        case "today":
                            match = t.deletedAt == null && !t.completed && !t.isDraft
                                && (t.dueDate == null || t.dueDate.compareTo(today) <= 0);
                            break;
                        case "scheduled":
                            match = t.deletedAt == null && !t.completed && !t.isDraft && t.dueDate != null;
                            break;
                        case "drafts":
                            match = t.deletedAt == null && !t.completed && t.isDraft;
                            break;
                        case "recurring":
                            match = t.deletedAt == null && !t.completed && !t.isDraft
                                && t.recurrence != null && t.recurrence.type != null && !t.recurrence.type.isEmpty();
                            break;
                        case "archived":
                            match = t.deletedAt == null && t.completed;
                            break;
                        case "trash":
                            match = t.deletedAt != null;
                            break;
                    }
                    if (match) {
                        out.add(t);
                        if (("today".equals(category) || "scheduled".equals(category))
                            && t.dueDate != null && t.dueDate.compareTo(today) < 0
                            && t.recurrence != null && t.recurrence.type != null && !t.recurrence.type.isEmpty()
                            && DateUtils.doesRecurrenceMatchDate(t, today)) {
                            TaskItem proj = t.copy();
                            proj.dueDate = today;
                            proj.isProjectedOccurrence = true;
                            out.add(proj);
                        }
                    }
                }
            }
            if ("trash".equals(category)) {
                Collections.sort(out, (a, b) -> Long.compare(
                    b.deletedAt != null ? b.deletedAt : 0,
                    a.deletedAt != null ? a.deletedAt : 0));
            } else if ("archived".equals(category)) {
                Collections.sort(out, (a, b) -> Long.compare(
                    b.completedAt != null ? b.completedAt : b.updatedAt,
                    a.completedAt != null ? a.completedAt : a.updatedAt));
            } else {
                sortTasks(out, "today".equals(category) || "scheduled".equals(category));
            }
            return out;
        }

        List<TaskItem> getOverdueTasks() {
            Calendar now = Calendar.getInstance();
            List<TaskItem> out = new ArrayList<>();
            synchronized (DATA_LOCK) {
                for (TaskItem t : tasks) {
                    if (DateUtils.isTaskOverdue(t, now)) out.add(t);
                }
            }
            sortTasks(out, true);
            return out;
        }

        CategoryCounts getCounts() {
            CategoryCounts c = new CategoryCounts();
            String today = DateUtils.todayStr();
            Calendar now = Calendar.getInstance();
            synchronized (DATA_LOCK) {
                for (TaskItem t : tasks) {
                    if (t.deletedAt != null) {
                        c.trash++;
                        continue;
                    }
                    if (t.completed) {
                        c.archived++;
                        continue;
                    }
                    if (t.isDraft) {
                        c.drafts++;
                        continue;
                    }
                    boolean hasTodayProj = t.dueDate != null && t.dueDate.compareTo(today) < 0
                        && t.recurrence != null && t.recurrence.type != null && !t.recurrence.type.isEmpty()
                        && DateUtils.doesRecurrenceMatchDate(t, today);
                    if (t.dueDate == null || t.dueDate.compareTo(today) <= 0) c.today++;
                    if (hasTodayProj) c.today++;
                    if (t.dueDate != null) {
                        c.scheduled++;
                        if (hasTodayProj) c.scheduled++;
                    }
                    if (t.recurrence != null && t.recurrence.type != null && !t.recurrence.type.isEmpty()) c.recurring++;
                    if (DateUtils.isTaskOverdue(t, now)) c.overdue++;
                }
            }
            return c;
        }

        DailyProgress getDailyProgress() {
            DailyProgress p = new DailyProgress();
            String today = DateUtils.todayStr();
            Calendar todayCalStart = DateUtils.parseDateCal(today);
            long startMs = todayCalStart != null ? todayCalStart.getTimeInMillis() : 0;
            long endMs = startMs + 24L * 60L * 60L * 1000L;

            synchronized (DATA_LOCK) {
                for (TaskItem t : tasks) {
                    if (t.deletedAt != null || t.isDraft) continue;
                    if (!t.completed) {
                        if (t.dueDate == null || t.dueDate.compareTo(today) <= 0) p.pending++;
                    } else if (t.completedAt != null && t.completedAt >= startMs && t.completedAt < endMs) {
                        p.completed++;
                    }
                }
            }
            p.total = p.completed + p.pending;
            p.percent = p.total > 0 ? Math.round((p.completed * 100f) / p.total) : 0;
            return p;
        }

        Map<String, List<TaskItem>> getTasksDateMap(String rangeStart, String rangeEnd) {
            Map<String, List<TaskItem>> map = new HashMap<>();
            synchronized (DATA_LOCK) {
                for (TaskItem t : tasks) {
                    if (t.deletedAt != null || t.isDraft || t.dueDate == null) continue;
                    boolean baseExcluded = !t.completed && t.recurrence != null && DateUtils.isDateExcluded(t.dueDate, t.recurrence);
                    if (!baseExcluded) addToDateMap(map, t.dueDate, t);
                    if (!t.completed && t.recurrence != null && t.recurrence.type != null && !t.recurrence.type.isEmpty()
                        && rangeEnd != null) {
                        String startCursor = (rangeStart != null && rangeStart.compareTo(t.dueDate) > 0)
                            ? rangeStart
                            : DateUtils.addDays(t.dueDate, 1);
                        String cur = startCursor;
                        int guard = 0;
                        while (guard < 60 && cur.compareTo(rangeEnd) <= 0) {
                            if (cur.compareTo(t.dueDate) > 0 && DateUtils.doesRecurrenceMatchDate(t, cur)) {
                                TaskItem proj = t.copy();
                                proj.dueDate = cur;
                                proj.isProjectedOccurrence = true;
                                addToDateMap(map, cur, proj);
                            }
                            cur = DateUtils.addDays(cur, 1);
                            guard++;
                        }
                    }
                }
            }
            for (List<TaskItem> dayList : map.values()) {
                sortTasks(dayList, false);
            }
            return map;
        }

        private void addToDateMap(Map<String, List<TaskItem>> map, String dateStr, TaskItem item) {
            List<TaskItem> list = map.get(dateStr);
            if (list == null) {
                list = new ArrayList<>();
                map.put(dateStr, list);
            }
            list.add(item);
        }

        String exportJsonString() throws JSONException {
            JSONObject root = new JSONObject();
            Date nowDate = new Date();
            Calendar now = Calendar.getInstance();
            root.put("app", "Tarefas");
            root.put("version", 3);
            root.put("exportedAt", nowDate.getTime());
            root.put("exportedAtLocal", DateUtils.formatBackupTimestamp(nowDate));

            synchronized (DATA_LOCK) {
                JSONArray tagArr = new JSONArray();
                for (TagItem tg : tags) tagArr.put(tg.toJson());
                root.put("tags", tagArr);

                JSONArray taskArr = new JSONArray();
                JSONArray overdueRec = new JSONArray();
                for (TaskItem tk : tasks) {
                    taskArr.put(tk.toJson());
                    if (!tk.completed && tk.deletedAt == null && !tk.isDraft
                        && tk.recurrence != null && DateUtils.isTaskOverdue(tk, now)) {
                        JSONObject o = new JSONObject();
                        o.put("taskId", tk.id);
                        o.put("title", tk.title);
                        o.put("dueDate", tk.dueDate);
                        o.put("overdueCount", DateUtils.getTaskOverdueCount(tk, now));
                        overdueRec.put(o);
                    }
                }
                root.put("tasks", taskArr);
                root.put("overdueRecurring", overdueRec);
            }
            return root.toString(2);
        }

        ImportResult importJsonString(Context ctx, String rawJson, String mode) throws Exception {
            String trimmed = rawJson != null ? rawJson.trim() : "";
            if (trimmed.isEmpty()) throw new IllegalArgumentException("JSON vazio");

            List<TaskItem> incomingTasks = new ArrayList<>();
            List<TagItem> incomingTags = new ArrayList<>();

            if (trimmed.startsWith("[")) {
                JSONArray arr = new JSONArray(trimmed);
                for (int i = 0; i < arr.length(); i++) {
                    TaskItem t = taskFromJson(arr.optJSONObject(i));
                    if (t != null) incomingTasks.add(t);
                }
            } else {
                JSONObject root = new JSONObject(trimmed);
                parseStoreJson(root, incomingTasks, incomingTags);
            }

            int imported = 0;
            int skipped = 0;

            synchronized (DATA_LOCK) {
                Map<String, String> incomingTagIdToFinalId = new HashMap<>();
                for (TagItem it : incomingTags) {
                    String norm = normalizeText(it.name);
                    String matchId = null;
                    if (!"replace".equals(mode)) {
                        for (TagItem ex : tags) {
                            if (normalizeText(ex.name).equals(norm)) {
                                matchId = ex.id;
                                break;
                            }
                        }
                    }
                    if (matchId == null) {
                        TagItem cloned = new TagItem(it.id, it.name, it.createdAt);
                        incomingTagIdToFinalId.put(it.id, cloned.id);
                        if ("replace".equals(mode)) {
                            // Will replace below
                        } else {
                            tags.add(cloned);
                        }
                    } else {
                        incomingTagIdToFinalId.put(it.id, matchId);
                    }
                }

                if ("replace".equals(mode)) {
                    tags.clear();
                    for (TagItem it : incomingTags) {
                        boolean dup = false;
                        for (TagItem ex : tags) {
                            if (ex.id.equals(it.id)) { dup = true; break; }
                        }
                        if (!dup) tags.add(new TagItem(it.id, it.name, it.createdAt));
                    }
                    tasks.clear();
                    for (TaskItem tk : incomingTasks) {
                        tasks.add(tk);
                        imported++;
                    }
                } else {
                    Set<String> existingIds = new HashSet<>();
                    Set<String> existingKeys = new HashSet<>();
                    for (TaskItem ex : tasks) {
                        existingIds.add(ex.id);
                        existingKeys.add(normalizeText(ex.title) + "|" + (ex.dueDate != null ? ex.dueDate : "") + "|" + (ex.dueTime != null ? ex.dueTime : ""));
                    }
                    for (TaskItem tk : incomingTasks) {
                        // Remap tag ids if merged by name
                        List<String> remappedTags = new ArrayList<>();
                        for (String tid : tk.tags) {
                            String mapped = incomingTagIdToFinalId.getOrDefault(tid, tid);
                            if (!remappedTags.contains(mapped)) remappedTags.add(mapped);
                        }
                        tk.tags = remappedTags;

                        String key = normalizeText(tk.title) + "|" + (tk.dueDate != null ? tk.dueDate : "") + "|" + (tk.dueTime != null ? tk.dueTime : "");
                        if (existingIds.contains(tk.id) || existingKeys.contains(key)) {
                            skipped++;
                        } else {
                            tasks.add(tk);
                            existingIds.add(tk.id);
                            existingKeys.add(key);
                            imported++;
                        }
                    }
                }
            }
            saveData(ctx);
            return new ImportResult(imported, skipped);
        }
    }

    static final class NotificationScheduler {
        static void ensureChannels(Context ctx) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            NotificationChannel dueCh = new NotificationChannel(
                CHANNEL_DUE_ID,
                "Lembretes de Tarefas",
                NotificationManager.IMPORTANCE_HIGH
            );
            dueCh.setDescription("Alertas no horário agendado das tarefas");
            dueCh.enableVibration(true);
            nm.createNotificationChannel(dueCh);

            NotificationChannel overdueCh = new NotificationChannel(
                CHANNEL_OVERDUE_ID,
                "Tarefas Atrasadas",
                NotificationManager.IMPORTANCE_DEFAULT
            );
            overdueCh.setDescription("Resumo de tarefas atrasadas a cada 10 minutos");
            nm.createNotificationChannel(overdueCh);
        }

        static boolean hasNotificationPermission(Context ctx) {
            if (Build.VERSION.SDK_INT >= 33) {
                return ctx.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
            }
            return true;
        }

        private static PendingIntent duePendingIntent(Context ctx, String taskId, String title, String dueTime, int reqCode, int flags) {
            Intent intent = new Intent(ctx, TaskNotificationReceiver.class);
            intent.setAction(ACTION_NOTIFY_DUE);
            intent.putExtra(EXTRA_TASK_ID, taskId);
            intent.putExtra("title", title);
            intent.putExtra("due_time", dueTime);
            return PendingIntent.getBroadcast(ctx, reqCode, intent, flags | PendingIntent.FLAG_IMMUTABLE);
        }

        private static PendingIntent overduePendingIntent(Context ctx, int flags) {
            Intent intent = new Intent(ctx, TaskNotificationReceiver.class);
            intent.setAction(ACTION_NOTIFY_OVERDUE);
            return PendingIntent.getBroadcast(ctx, 900101, intent, flags | PendingIntent.FLAG_IMMUTABLE);
        }

        static void rescheduleAll(Context ctx) {
            ensureChannels(ctx);
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;

            TaskStore store = TaskStore.get(ctx);
            // Cancel overdue alarm first
            PendingIntent existingOverdue = overduePendingIntent(ctx, PendingIntent.FLAG_NO_CREATE);
            if (existingOverdue != null) {
                am.cancel(existingOverdue);
                existingOverdue.cancel();
            }

            if (!store.notificationsEnabled || !hasNotificationPermission(ctx)) {
                return;
            }

            long nowMs = System.currentTimeMillis();
            long horizonMs = nowMs + 30L * 24L * 60L * 60L * 1000L;
            List<TaskItem> upcoming = new ArrayList<>();
            boolean hasAnyOverdue = false;
            long earliestDueTriggerMs = Long.MAX_VALUE;
            Calendar nowCal = Calendar.getInstance();

            synchronized (DATA_LOCK) {
                for (TaskItem t : store.tasks) {
                    if (t.completed || t.deletedAt != null || t.isDraft) continue;
                    boolean overdueNow = DateUtils.isTaskOverdue(t, nowCal);
                    if (overdueNow) hasAnyOverdue = true;
                    if (t.dueDate != null && t.dueTime != null && t.dueTime.matches("\\d{2}:\\d{2}")) {
                        Calendar c = DateUtils.parseDateCal(t.dueDate);
                        if (c != null) {
                            c.set(Calendar.HOUR_OF_DAY, Integer.parseInt(t.dueTime.substring(0, 2)));
                            c.set(Calendar.MINUTE, Integer.parseInt(t.dueTime.substring(3, 5)));
                            c.set(Calendar.SECOND, 0);
                            c.set(Calendar.MILLISECOND, 0);
                            long trigger = c.getTimeInMillis();
                            if (trigger >= nowMs - 60_000L && trigger <= horizonMs) {
                                upcoming.add(t);
                                if (!overdueNow && trigger + OVERDUE_REMINDER_INTERVAL_MS > nowMs) {
                                    earliestDueTriggerMs = Math.min(earliestDueTriggerMs, trigger);
                                }
                            }
                        }
                    }
                }
            }

            Collections.sort(upcoming, (a, b) -> {
                String ka = a.dueDate + " " + a.dueTime;
                String kb = b.dueDate + " " + b.dueTime;
                return ka.compareTo(kb);
            });

            int limit = Math.min(16, upcoming.size());
            for (int i = 0; i < limit; i++) {
                TaskItem t = upcoming.get(i);
                Calendar c = DateUtils.parseDateCal(t.dueDate);
                if (c == null) continue;
                c.set(Calendar.HOUR_OF_DAY, Integer.parseInt(t.dueTime.substring(0, 2)));
                c.set(Calendar.MINUTE, Integer.parseInt(t.dueTime.substring(3, 5)));
                c.set(Calendar.SECOND, 0);
                long trigger = Math.max(nowMs + 1500L, c.getTimeInMillis());
                int reqCode = (t.id + "|" + t.dueDate + "|" + t.dueTime).hashCode();
                PendingIntent pi = duePendingIntent(ctx, t.id, DateUtils.formatDynamicTitle(t, c), t.dueTime, reqCode, PendingIntent.FLAG_UPDATE_CURRENT);
                scheduleWakeup(am, trigger, pi);
            }

            if (hasAnyOverdue) {
                long targetOverdueMs;
                if (store.lastOverdueNotifyAt > 0L && (nowMs - store.lastOverdueNotifyAt) < OVERDUE_REMINDER_INTERVAL_MS) {
                    targetOverdueMs = Math.max(nowMs + 1500L, store.lastOverdueNotifyAt + OVERDUE_REMINDER_INTERVAL_MS);
                } else if (store.nextOverdueAlarmAt > nowMs + 1500L && store.nextOverdueAlarmAt <= nowMs + OVERDUE_REMINDER_INTERVAL_MS) {
                    targetOverdueMs = store.nextOverdueAlarmAt;
                } else {
                    targetOverdueMs = nowMs + OVERDUE_REMINDER_INTERVAL_MS;
                }
                store.nextOverdueAlarmAt = targetOverdueMs;
                PendingIntent piOver = overduePendingIntent(ctx, PendingIntent.FLAG_UPDATE_CURRENT);
                scheduleWakeup(am, targetOverdueMs, piOver);
            } else if (earliestDueTriggerMs < Long.MAX_VALUE) {
                long targetOverdueMs = Math.max(nowMs + 1500L, earliestDueTriggerMs + OVERDUE_REMINDER_INTERVAL_MS);
                store.nextOverdueAlarmAt = targetOverdueMs;
                PendingIntent piOver = overduePendingIntent(ctx, PendingIntent.FLAG_UPDATE_CURRENT);
                scheduleWakeup(am, targetOverdueMs, piOver);
            } else {
                store.nextOverdueAlarmAt = 0L;
            }
        }

        private static final class Api31AlarmHelper {
            static boolean canScheduleExactAlarms(AlarmManager am) {
                return am.canScheduleExactAlarms();
            }
        }

        private static void scheduleWakeup(AlarmManager am, long triggerAtMs, PendingIntent pi) {
            try {
                if (Build.VERSION.SDK_INT >= 31 && !Api31AlarmHelper.canScheduleExactAlarms(am)) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi);
                } else {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi);
                }
            } catch (SecurityException se) {
                try {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi);
                } catch (Exception ignored) {}
            } catch (Exception ignored) {}
        }
    }

    public static final class TaskNotificationReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            TaskStore store = TaskStore.get(context);
            if (!store.notificationsEnabled || !NotificationScheduler.hasNotificationPermission(context)) return;

            NotificationScheduler.ensureChannels(context);
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            String action = intent.getAction();
            if (ACTION_NOTIFY_DUE.equals(action)) {
                String taskId = intent.getStringExtra(EXTRA_TASK_ID);
                TaskItem t = store.getTaskById(taskId);
                if (t == null || t.completed || t.deletedAt != null || t.isDraft) return;
                String occKey = t.id + "|" + t.dueDate + "|" + t.dueTime;
                synchronized (DATA_LOCK) {
                    if (store.notifiedDueKeys.contains(occKey)) return;
                    store.notifiedDueKeys.add(occKey);
                    if (store.notifiedDueKeys.size() > 80) store.notifiedDueKeys.clear();
                }
                store.savePrefs(context);

                Intent openIntent = new Intent(context, MainActivity.class);
                openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                openIntent.putExtra(EXTRA_TASK_ID, t.id);
                PendingIntent pi = PendingIntent.getActivity(context, t.id.hashCode(), openIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

                String subtitle = t.dueTime != null ? "Agendada para " + t.dueTime : "Tarefa agendada para agora";
                Notification.Builder nb = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(context, CHANNEL_DUE_ID)
                    : new Notification.Builder(context);
                nb.setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(DateUtils.formatDynamicTitle(t, Calendar.getInstance()))
                    .setContentText(subtitle)
                    .setAutoCancel(true)
                    .setColor(0xFFFFD866)
                    .setContentIntent(pi);
                nm.notify(t.id.hashCode(), nb.build());
                NotificationScheduler.rescheduleAll(context);
            } else if (ACTION_NOTIFY_OVERDUE.equals(action)) {
                List<TaskItem> overdue = store.getOverdueTasks();
                if (!overdue.isEmpty()) {
                    long nowMs = System.currentTimeMillis();
                    if (store.lastOverdueNotifyAt <= 0L || (nowMs - store.lastOverdueNotifyAt) >= (OVERDUE_REMINDER_INTERVAL_MS - 60_000L)) {
                        store.lastOverdueNotifyAt = nowMs;
                        store.nextOverdueAlarmAt = 0L;
                        store.savePrefs(context);

                        Calendar now = Calendar.getInstance();
                        int totalOcc = 0;
                        for (TaskItem t : overdue) totalOcc += DateUtils.getTaskOverdueCount(t, now);

                        Intent openIntent = new Intent(context, MainActivity.class);
                        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                        PendingIntent pi = PendingIntent.getActivity(context, 900102, openIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

                        String title = overdue.size() == 1
                            ? "1 tarefa atrasada"
                            : overdue.size() + " tarefas atrasadas";
                        String firstTitle = DateUtils.formatDynamicTitle(overdue.get(0), now);
                        String body;
                        if (overdue.size() == 1) {
                            body = totalOcc > 1
                                ? firstTitle + " (" + totalOcc + "x)"
                                : firstTitle;
                        } else {
                            body = firstTitle + " e mais " + (overdue.size() - 1)
                                + (totalOcc > overdue.size() ? " (" + totalOcc + " ocorrências)" : "");
                        }

                        Notification.Builder nb = Build.VERSION.SDK_INT >= 26
                            ? new Notification.Builder(context, CHANNEL_OVERDUE_ID)
                            : new Notification.Builder(context);
                        nb.setSmallIcon(R.drawable.ic_notification)
                            .setContentTitle(title)
                            .setContentText(body)
                            .setWhen(nowMs)
                            .setShowWhen(true)
                            .setAutoCancel(true)
                            .setColor(0xFFFF6188)
                            .setContentIntent(pi);
                        nm.notify(900102, nb.build());
                    }
                }
                NotificationScheduler.rescheduleAll(context);
            }
        }
    }

    public static final class BootReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            NotificationScheduler.rescheduleAll(context);
            WidgetHelper.updateAllWidgets(context);
        }
    }

    static final class WidgetHelper {
        static void updateAllWidgets(Context ctx) {
            if (ctx == null) return;
            try {
                Context appCtx = ctx.getApplicationContext();
                AppWidgetManager awm = AppWidgetManager.getInstance(appCtx);
                if (awm == null) return;

                int[] todayIds = awm.getAppWidgetIds(new ComponentName(appCtx, TodayWidgetProvider.class));
                if (todayIds != null && todayIds.length > 0) {
                    updateCategoryWidgets(appCtx, awm, todayIds, "today");
                    awm.notifyAppWidgetViewDataChanged(todayIds, R.id.widget_list);
                }

                int[] scheduledIds = awm.getAppWidgetIds(new ComponentName(appCtx, ScheduledWidgetProvider.class));
                if (scheduledIds != null && scheduledIds.length > 0) {
                    updateCategoryWidgets(appCtx, awm, scheduledIds, "scheduled");
                    awm.notifyAppWidgetViewDataChanged(scheduledIds, R.id.widget_list);
                }
            } catch (Exception ignored) {}
        }

        static void updateCategoryWidgets(Context ctx, AppWidgetManager awm, int[] appWidgetIds, String category) {
            if (ctx == null || awm == null || appWidgetIds == null || appWidgetIds.length == 0) return;
            TaskStore store = TaskStore.get(ctx);
            ThemePalette pal = ThemePalette.resolve(ctx, store.themeMode, store.themeName);
            List<TaskItem> items = store.getTasksForCategory(category, null);
            DailyProgress dp = store.getDailyProgress();
            Calendar now = Calendar.getInstance();
            int overdueCount = 0;
            for (TaskItem t : items) {
                if (!t.isProjectedOccurrence && DateUtils.isTaskOverdue(t, now)) overdueCount++;
            }

            boolean isToday = "today".equals(category);
            for (int appWidgetId : appWidgetIds) {
                RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_tasks);

                rv.setInt(R.id.widget_root, "setBackgroundResource",
                    pal.isLight ? R.drawable.widget_bg_light : R.drawable.widget_bg_dark);
                rv.setInt(R.id.widget_header, "setBackgroundResource",
                    pal.isLight ? R.drawable.widget_header_bg_light : R.drawable.widget_header_bg_dark);
                rv.setInt(R.id.widget_header_divider, "setColorFilter", pal.borderSubtle);

                rv.setImageViewResource(R.id.widget_header_icon,
                    isToday ? R.drawable.ic_widget_sun : R.drawable.ic_widget_calendar);
                rv.setInt(R.id.widget_header_icon, "setColorFilter",
                    isToday ? pal.monoYellow : pal.monoCyan);

                rv.setTextViewText(R.id.widget_title, isToday ? "Hoje" : "Agendadas");
                rv.setTextColor(R.id.widget_title, pal.textPrimary);

                String subtitle;
                int subColor;
                if (isToday) {
                    if (overdueCount > 0) {
                        subtitle = (overdueCount == 1 ? "1 em atraso" : overdueCount + " em atraso")
                            + (dp.total > 0 ? " · " + dp.completed + "/" + dp.total : "");
                        subColor = pal.monoRed;
                    } else if (dp.total > 0) {
                        subtitle = dp.pending == 0
                            ? "Tudo concluído (" + dp.completed + "/" + dp.total + ")"
                            : dp.completed + "/" + dp.total + " concluídas · " + dp.percent + "%";
                        subColor = dp.pending == 0 ? pal.monoGreen : pal.textMuted;
                    } else {
                        subtitle = DateUtils.formatDateFull(DateUtils.todayStr());
                        subColor = pal.textMuted;
                    }
                } else {
                    if (overdueCount > 0) {
                        subtitle = (overdueCount == 1 ? "1 atrasada" : overdueCount + " atrasadas")
                            + " · " + items.size() + " no total";
                        subColor = pal.monoRed;
                    } else if (!items.isEmpty()) {
                        TaskItem first = items.get(0);
                        subtitle = "Próxima: " + DateUtils.formatDateLabel(first.dueDate, first.dueTime);
                        subColor = pal.textMuted;
                    } else {
                        subtitle = "Sem tarefas agendadas";
                        subColor = pal.textMuted;
                    }
                }
                rv.setTextViewText(R.id.widget_subtitle, subtitle);
                rv.setTextColor(R.id.widget_subtitle, subColor);
                rv.setViewVisibility(R.id.widget_subtitle, subtitle.isEmpty() ? View.GONE : View.VISIBLE);

                String pillText = (isToday && items.isEmpty() && dp.total > 0) ? "✓" : String.valueOf(items.size());
                int pillColor = isToday
                    ? ((items.isEmpty() && dp.total > 0) ? pal.monoGreen : pal.monoYellow)
                    : pal.monoCyan;
                rv.setTextViewText(R.id.widget_count_pill, pillText);
                rv.setTextColor(R.id.widget_count_pill, pillColor);
                rv.setInt(R.id.widget_count_pill, "setBackgroundResource",
                    pal.isLight ? R.drawable.widget_pill_light : R.drawable.widget_pill_dark);

                rv.setInt(R.id.widget_add_btn, "setBackgroundResource",
                    pal.isLight ? R.drawable.widget_add_btn_light : R.drawable.widget_add_btn_dark);
                rv.setInt(R.id.widget_add_btn, "setColorFilter", pal.accentBtnFg);

                rv.setInt(R.id.widget_empty_icon, "setColorFilter",
                    (isToday && dp.total > 0) ? pal.monoGreen : pal.textDim);
                rv.setTextViewText(R.id.widget_empty_title,
                    isToday
                        ? (dp.total > 0 ? "Tudo em dia por hoje!" : "Nenhuma tarefa para hoje")
                        : "Nenhuma tarefa agendada");
                rv.setTextColor(R.id.widget_empty_title, pal.textPrimary);
                rv.setTextViewText(R.id.widget_empty_sub,
                    isToday ? "Toque no + para adicionar" : "Toque no + para agendar");
                rv.setTextColor(R.id.widget_empty_sub, pal.textMuted);

                Intent openCatIntent = new Intent(ctx, MainActivity.class);
                openCatIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                openCatIntent.putExtra(EXTRA_CATEGORY, category);
                PendingIntent openCatPi = PendingIntent.getActivity(
                    ctx,
                    ("open_" + category + "_" + appWidgetId).hashCode(),
                    openCatIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                rv.setOnClickPendingIntent(R.id.widget_header, openCatPi);
                rv.setOnClickPendingIntent(R.id.widget_empty_view, openCatPi);

                Intent addIntent = new Intent(ctx, MainActivity.class);
                addIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                addIntent.putExtra(EXTRA_CATEGORY, category);
                addIntent.putExtra(EXTRA_FOCUS_COMPOSER, true);
                PendingIntent addPi = PendingIntent.getActivity(
                    ctx,
                    ("add_" + category + "_" + appWidgetId).hashCode(),
                    addIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                rv.setOnClickPendingIntent(R.id.widget_add_btn, addPi);

                Intent svcIntent = new Intent(ctx, TaskWidgetService.class);
                svcIntent.putExtra(EXTRA_CATEGORY, category);
                svcIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
                svcIntent.setData(Uri.parse("tarefas://widget/" + category + "/" + appWidgetId));
                rv.setRemoteAdapter(R.id.widget_list, svcIntent);
                rv.setEmptyView(R.id.widget_list, R.id.widget_empty_view);

                Intent tplIntent = new Intent(ctx, WidgetRouterActivity.class);
                PendingIntent tplPi = PendingIntent.getActivity(
                    ctx,
                    ("tpl_" + category + "_" + appWidgetId).hashCode(),
                    tplIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
                rv.setPendingIntentTemplate(R.id.widget_list, tplPi);

                awm.updateAppWidget(appWidgetId, rv);
            }
        }
    }

    public static final class TodayWidgetProvider extends AppWidgetProvider {
        @Override
        public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
            WidgetHelper.updateCategoryWidgets(context, appWidgetManager, appWidgetIds, "today");
            appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetIds, R.id.widget_list);
        }

        @Override
        public void onAppWidgetOptionsChanged(Context context, AppWidgetManager appWidgetManager, int appWidgetId, Bundle newOptions) {
            WidgetHelper.updateCategoryWidgets(context, appWidgetManager, new int[]{appWidgetId}, "today");
        }
    }

    public static final class ScheduledWidgetProvider extends AppWidgetProvider {
        @Override
        public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
            WidgetHelper.updateCategoryWidgets(context, appWidgetManager, appWidgetIds, "scheduled");
            appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetIds, R.id.widget_list);
        }

        @Override
        public void onAppWidgetOptionsChanged(Context context, AppWidgetManager appWidgetManager, int appWidgetId, Bundle newOptions) {
            WidgetHelper.updateCategoryWidgets(context, appWidgetManager, new int[]{appWidgetId}, "scheduled");
        }
    }

    public static final class TaskWidgetService extends RemoteViewsService {
        @Override
        public RemoteViewsFactory onGetViewFactory(Intent intent) {
            return new TaskWidgetFactory(getApplicationContext(), intent);
        }
    }

    static final class TaskWidgetFactory implements RemoteViewsService.RemoteViewsFactory {
        private final Context ctx;
        private final String category;
        private List<TaskItem> items = new ArrayList<>();
        private ThemePalette pal;

        TaskWidgetFactory(Context ctx, Intent intent) {
            this.ctx = ctx;
            String cat = intent != null ? intent.getStringExtra(EXTRA_CATEGORY) : null;
            this.category = "scheduled".equals(cat) ? "scheduled" : "today";
        }

        @Override
        public void onCreate() {
            reload();
        }

        @Override
        public void onDataSetChanged() {
            reload();
        }

        private void reload() {
            long token = Binder.clearCallingIdentity();
            try {
                TaskStore store = TaskStore.get(ctx);
                pal = ThemePalette.resolve(ctx, store.themeMode, store.themeName);
                items = store.getTasksForCategory(category, null);
            } finally {
                Binder.restoreCallingIdentity(token);
            }
        }

        @Override
        public void onDestroy() {
            items.clear();
        }

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public RemoteViews getViewAt(int position) {
            if (position < 0 || position >= items.size()) {
                return new RemoteViews(ctx.getPackageName(), R.layout.widget_task_item);
            }
            TaskStore store = TaskStore.get(ctx);
            if (pal == null) pal = ThemePalette.resolve(ctx, store.themeMode, store.themeName);
            TaskItem t = items.get(position);
            Calendar now = Calendar.getInstance();
            String todayStr = DateUtils.toDateStr(now);
            boolean overdue = !t.isProjectedOccurrence && DateUtils.isTaskOverdue(t, now);
            int prioColor = pal.priorityColor(t.priority);

            RemoteViews row = new RemoteViews(ctx.getPackageName(), R.layout.widget_task_item);
            row.setInt(R.id.widget_item_root, "setBackgroundResource",
                overdue
                    ? (pal.isLight ? R.drawable.widget_item_overdue_light : R.drawable.widget_item_overdue_dark)
                    : (pal.isLight ? R.drawable.widget_item_bg_light : R.drawable.widget_item_bg_dark));
            row.setInt(R.id.widget_item_prio_bar, "setColorFilter", prioColor);
            row.setInt(R.id.widget_item_check_icon, "setColorFilter", prioColor);

            row.setTextViewText(R.id.widget_item_title, DateUtils.formatDynamicTitle(t, now));
            row.setTextColor(R.id.widget_item_title, pal.textPrimary);

            SpannableStringBuilder meta = new SpannableStringBuilder();
            if (overdue) {
                int occ = DateUtils.getTaskOverdueCount(t, now);
                String oLbl = occ > 1 ? "Atrasada (" + occ + "×)" : "Atrasada";
                int s = meta.length();
                meta.append(oLbl);
                meta.setSpan(new ForegroundColorSpan(pal.monoRed), s, meta.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                meta.setSpan(new StyleSpan(Typeface.BOLD), s, meta.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (t.isProjectedOccurrence) {
                int s = meta.length();
                meta.append("Prevista");
                meta.setSpan(new ForegroundColorSpan(pal.monoPurple), s, meta.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                meta.setSpan(new StyleSpan(Typeface.BOLD), s, meta.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }

            if (t.dueDate != null) {
                if (meta.length() > 0) appendMetaSep(meta, pal.textDim);
                String dLbl = DateUtils.formatDateLabel(t.dueDate, t.dueTime);
                int c = overdue
                    ? pal.monoRed
                    : (t.dueDate.equals(todayStr) ? pal.monoYellow : pal.monoCyan);
                int s = meta.length();
                meta.append(dLbl);
                meta.setSpan(new ForegroundColorSpan(c), s, meta.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (t.dueTime != null && !t.dueTime.isEmpty()) {
                if (meta.length() > 0) appendMetaSep(meta, pal.textDim);
                int s = meta.length();
                meta.append(t.dueTime);
                meta.setSpan(new ForegroundColorSpan(pal.monoYellow), s, meta.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }

            if (t.recurrence != null && t.recurrence.type != null && !t.recurrence.type.isEmpty()) {
                String recLbl = DateUtils.getRecurrenceLabel(t.recurrence);
                if (recLbl != null && !recLbl.isEmpty()) {
                    if (meta.length() > 0) appendMetaSep(meta, pal.textDim);
                    int s = meta.length();
                    meta.append("↻ ").append(recLbl);
                    meta.setSpan(new ForegroundColorSpan(pal.monoCyan), s, meta.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }

            if (!t.steps.isEmpty()) {
                int doneSteps = 0;
                for (StepItem st : t.steps) {
                    if (st.completed) doneSteps++;
                }
                if (meta.length() > 0) appendMetaSep(meta, pal.textDim);
                int s = meta.length();
                meta.append(doneSteps + "/" + t.steps.size());
                meta.setSpan(new ForegroundColorSpan(pal.textMuted), s, meta.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }

            if (!t.tags.isEmpty()) {
                TagItem tg = store.getTagById(t.tags.get(0));
                if (tg != null) {
                    if (meta.length() > 0) appendMetaSep(meta, pal.textDim);
                    int s = meta.length();
                    meta.append("#").append(tg.name);
                    meta.setSpan(new ForegroundColorSpan(pal.monoPurple), s, meta.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }

            if (meta.length() == 0) {
                row.setViewVisibility(R.id.widget_item_meta, View.GONE);
            } else {
                row.setViewVisibility(R.id.widget_item_meta, View.VISIBLE);
                row.setTextViewText(R.id.widget_item_meta, meta);
            }

            Intent toggleFill = new Intent();
            toggleFill.setAction(ACTION_WIDGET_TOGGLE_TASK);
            toggleFill.putExtra(EXTRA_TASK_ID, t.id);
            toggleFill.putExtra(EXTRA_CATEGORY, category);
            row.setOnClickFillInIntent(R.id.widget_item_check_box, toggleFill);

            Intent openFill = new Intent();
            openFill.setAction(ACTION_WIDGET_OPEN_TASK);
            openFill.putExtra(EXTRA_TASK_ID, t.id);
            openFill.putExtra(EXTRA_CATEGORY, category);
            row.setOnClickFillInIntent(R.id.widget_item_body, openFill);

            return row;
        }

        private static void appendMetaSep(SpannableStringBuilder sb, int color) {
            int s = sb.length();
            sb.append(" · ");
            sb.setSpan(new ForegroundColorSpan(color), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }

        @Override
        public RemoteViews getLoadingView() {
            return null;
        }

        @Override
        public int getViewTypeCount() {
            return 1;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public boolean hasStableIds() {
            return false;
        }
    }

    public static final class WidgetRouterActivity extends Activity {
        @Override
        protected void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            Intent intent = getIntent();
            if (intent != null) {
                String action = intent.getAction();
                String taskId = intent.getStringExtra(EXTRA_TASK_ID);
                String category = intent.getStringExtra(EXTRA_CATEGORY);
                if (ACTION_WIDGET_TOGGLE_TASK.equals(action) && taskId != null) {
                    TaskStore store = TaskStore.get(this);
                    TaskItem t = store.getTaskById(taskId);
                    if (t != null && !t.completed && t.deletedAt == null) {
                        boolean isRec = t.recurrence != null && t.recurrence.type != null && !t.recurrence.type.isEmpty();
                        store.toggleComplete(this, taskId, false);
                        android.widget.Toast.makeText(
                            getApplicationContext(),
                            isRec ? "Avançada para a próxima ocorrência" : "Tarefa concluída",
                            android.widget.Toast.LENGTH_SHORT
                        ).show();
                    }
                } else {
                    Intent open = new Intent(this, MainActivity.class);
                    open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    if (category != null) open.putExtra(EXTRA_CATEGORY, category);
                    if (taskId != null) open.putExtra(EXTRA_TASK_ID, taskId);
                    startActivity(open);
                }
            }
            finish();
            noAnim();
        }

        @SuppressWarnings("deprecation")
        private void noAnim() {
            try {
                overridePendingTransition(0, 0);
            } catch (Throwable ignored) {}
        }
    }

    static final class VectorIconView extends View {
        private String iconName;
        private int tintColor;
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rect = new RectF();

        VectorIconView(Context ctx, String iconName, int tintColor) {
            super(ctx);
            this.iconName = iconName;
            this.tintColor = tintColor;
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setStrokeJoin(Paint.Join.ROUND);
            fillPaint.setStyle(Paint.Style.FILL);
        }

        void setIcon(String iconName, int tintColor) {
            this.iconName = iconName;
            this.tintColor = tintColor;
            invalidate();
        }

        void setTintColor(int tintColor) {
            this.tintColor = tintColor;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;
            float s = Math.min(w, h) / 24f;
            canvas.save();
            canvas.translate((w - 24f * s) / 2f, (h - 24f * s) / 2f);
            canvas.scale(s, s);

            strokePaint.setColor(tintColor);
            strokePaint.setStrokeWidth(2.0f);
            fillPaint.setColor(tintColor);

            switch (iconName) {
                case "logo": {
                    strokePaint.setStrokeWidth(2.4f);
                    strokePaint.setShader(new LinearGradient(
                        2.5f, 2.5f, 21.5f, 21.5f,
                        new int[]{0xFFFFD866, 0xFFA9DC76, 0xFF78DCE8},
                        new float[]{0f, 0.55f, 1f},
                        Shader.TileMode.CLAMP));
                    rect.set(2.5f, 2.5f, 21.5f, 21.5f);
                    canvas.drawArc(rect, 0, 360, false, strokePaint);
                    strokePaint.setShader(null);
                    strokePaint.setColor(tintColor);
                    strokePaint.setStrokeWidth(2.5f);
                    path.reset();
                    path.moveTo(7.4f, 12.2f);
                    path.lineTo(10.6f, 15.4f);
                    path.lineTo(16.8f, 8.9f);
                    canvas.drawPath(path, strokePaint);
                    fillPaint.setColor(0xFFFF6188);
                    canvas.drawCircle(18.6f, 5.4f, 1.9f, fillPaint);
                    break;
                }
                case "search":
                    canvas.drawCircle(11f, 11f, 7.5f, strokePaint);
                    canvas.drawLine(16.5f, 16.5f, 21f, 21f, strokePaint);
                    break;
                case "x":
                    canvas.drawLine(6f, 6f, 18f, 18f, strokePaint);
                    canvas.drawLine(18f, 6f, 6f, 18f, strokePaint);
                    break;
                case "menu":
                    canvas.drawLine(4f, 6.5f, 20f, 6.5f, strokePaint);
                    canvas.drawLine(4f, 12f, 20f, 12f, strokePaint);
                    canvas.drawLine(4f, 17.5f, 20f, 17.5f, strokePaint);
                    break;
                case "sun":
                    canvas.drawCircle(12f, 12f, 4f, strokePaint);
                    for (int a = 0; a < 360; a += 45) {
                        double rad = Math.toRadians(a);
                        canvas.drawLine(
                            (float) (12 + Math.cos(rad) * 7.2), (float) (12 + Math.sin(rad) * 7.2),
                            (float) (12 + Math.cos(rad) * 9.5), (float) (12 + Math.sin(rad) * 9.5), strokePaint);
                    }
                    break;
                case "moon":
                    path.reset();
                    path.moveTo(20.2f, 14.5f);
                    path.cubicTo(18.5f, 18.8f, 13.7f, 21.1f, 9.2f, 19.6f);
                    path.cubicTo(4.7f, 18.1f, 2.4f, 13.2f, 4.1f, 8.7f);
                    path.cubicTo(5.2f, 5.7f, 7.9f, 3.8f, 10.9f, 3.4f);
                    path.cubicTo(9.4f, 6.8f, 10.3f, 11.1f, 13.4f, 13.4f);
                    path.cubicTo(15.5f, 15.0f, 18.0f, 15.3f, 20.2f, 14.5f);
                    path.close();
                    canvas.drawPath(path, strokePaint);
                    break;
                case "monitor":
                    rect.set(2.5f, 3.5f, 21.5f, 16.5f);
                    canvas.drawRoundRect(rect, 2f, 2f, strokePaint);
                    canvas.drawLine(8f, 20.5f, 16f, 20.5f, strokePaint);
                    canvas.drawLine(12f, 16.5f, 12f, 20.5f, strokePaint);
                    break;
                case "calendar":
                    rect.set(3f, 4f, 21f, 21f);
                    canvas.drawRoundRect(rect, 2.5f, 2.5f, strokePaint);
                    canvas.drawLine(16f, 2f, 16f, 6f, strokePaint);
                    canvas.drawLine(8f, 2f, 8f, 6f, strokePaint);
                    canvas.drawLine(3f, 9.5f, 21f, 9.5f, strokePaint);
                    break;
                case "calendarGrid":
                    rect.set(3f, 4f, 21f, 21f);
                    canvas.drawRoundRect(rect, 2.5f, 2.5f, strokePaint);
                    canvas.drawLine(16f, 2f, 16f, 6f, strokePaint);
                    canvas.drawLine(8f, 2f, 8f, 6f, strokePaint);
                    canvas.drawLine(3f, 9.5f, 21f, 9.5f, strokePaint);
                    canvas.drawCircle(8f, 14f, 1f, fillPaint);
                    canvas.drawCircle(12f, 14f, 1f, fillPaint);
                    canvas.drawCircle(16f, 14f, 1f, fillPaint);
                    canvas.drawCircle(8f, 18f, 1f, fillPaint);
                    canvas.drawCircle(12f, 18f, 1f, fillPaint);
                    break;
                case "archive":
                    rect.set(2.5f, 3.5f, 21.5f, 8f);
                    canvas.drawRoundRect(rect, 1.5f, 1.5f, strokePaint);
                    rect.set(4f, 8f, 20f, 20.5f);
                    canvas.drawRoundRect(rect, 1.5f, 1.5f, strokePaint);
                    canvas.drawLine(10f, 12.5f, 14f, 12.5f, strokePaint);
                    break;
                case "repeat":
                    path.reset();
                    path.moveTo(17f, 2f); path.lineTo(20.5f, 5.5f); path.lineTo(17f, 9f);
                    canvas.drawPath(path, strokePaint);
                    path.reset();
                    path.moveTo(4f, 11f); path.lineTo(4f, 8.5f);
                    path.cubicTo(4f, 6.8f, 5.3f, 5.5f, 7f, 5.5f);
                    path.lineTo(20f, 5.5f);
                    canvas.drawPath(path, strokePaint);
                    path.reset();
                    path.moveTo(7f, 22f); path.lineTo(3.5f, 18.5f); path.lineTo(7f, 15f);
                    canvas.drawPath(path, strokePaint);
                    path.reset();
                    path.moveTo(20f, 13f); path.lineTo(20f, 15.5f);
                    path.cubicTo(20f, 17.2f, 18.7f, 18.5f, 17f, 18.5f);
                    path.lineTo(4f, 18.5f);
                    canvas.drawPath(path, strokePaint);
                    break;
                case "trash":
                    canvas.drawLine(3.5f, 6f, 20.5f, 6f, strokePaint);
                    canvas.drawLine(9f, 3.5f, 15f, 3.5f, strokePaint);
                    rect.set(5.5f, 6f, 18.5f, 20.5f);
                    canvas.drawRoundRect(rect, 2f, 2f, strokePaint);
                    canvas.drawLine(10f, 10.5f, 10f, 16.5f, strokePaint);
                    canvas.drawLine(14f, 10.5f, 14f, 16.5f, strokePaint);
                    break;
                case "check":
                    strokePaint.setStrokeWidth(2.4f);
                    path.reset();
                    path.moveTo(5f, 12.5f); path.lineTo(9.8f, 17.2f); path.lineTo(19f, 7.2f);
                    canvas.drawPath(path, strokePaint);
                    break;
                case "moreVertical":
                    canvas.drawCircle(12f, 5.5f, 1.4f, fillPaint);
                    canvas.drawCircle(12f, 12f, 1.4f, fillPaint);
                    canvas.drawCircle(12f, 18.5f, 1.4f, fillPaint);
                    break;
                case "flag":
                    canvas.drawLine(5f, 21f, 5f, 4f, strokePaint);
                    path.reset();
                    path.moveTo(5f, 4.5f);
                    path.lineTo(19f, 4.5f);
                    path.lineTo(16f, 9f);
                    path.lineTo(19f, 13.5f);
                    path.lineTo(5f, 13.5f);
                    canvas.drawPath(path, strokePaint);
                    break;
                case "tag":
                    path.reset();
                    path.moveTo(12f, 3f); path.lineTo(20.5f, 11.5f);
                    path.lineTo(12.5f, 19.5f); path.lineTo(4f, 11f);
                    path.lineTo(4f, 3f); path.close();
                    canvas.drawPath(path, strokePaint);
                    canvas.drawCircle(8f, 7.2f, 1.2f, fillPaint);
                    break;
                case "edit":
                    path.reset();
                    path.moveTo(16.5f, 3.8f); path.lineTo(20.2f, 7.5f);
                    path.lineTo(8.2f, 19.5f); path.lineTo(4f, 20f);
                    path.lineTo(4.5f, 15.8f); path.close();
                    canvas.drawPath(path, strokePaint);
                    break;
                case "clock":
                    canvas.drawCircle(12f, 12f, 9f, strokePaint);
                    path.reset();
                    path.moveTo(12f, 7f); path.lineTo(12f, 12f); path.lineTo(15.5f, 14f);
                    canvas.drawPath(path, strokePaint);
                    break;
                case "alert":
                    canvas.drawCircle(12f, 12f, 9f, strokePaint);
                    canvas.drawLine(12f, 7.5f, 12f, 13f, strokePaint);
                    canvas.drawCircle(12f, 16.3f, 1.1f, fillPaint);
                    break;
                case "fileText":
                    path.reset();
                    path.moveTo(6f, 3f); path.lineTo(14.5f, 3f); path.lineTo(19f, 7.5f);
                    path.lineTo(19f, 20.5f); path.lineTo(6f, 20.5f); path.close();
                    canvas.drawPath(path, strokePaint);
                    canvas.drawLine(9f, 12f, 16f, 12f, strokePaint);
                    canvas.drawLine(9f, 16f, 14f, 16f, strokePaint);
                    break;
                case "arrowUp":
                    strokePaint.setStrokeWidth(2.3f);
                    canvas.drawLine(12f, 19f, 12f, 5f, strokePaint);
                    path.reset();
                    path.moveTo(6f, 11f); path.lineTo(12f, 5f); path.lineTo(18f, 11f);
                    canvas.drawPath(path, strokePaint);
                    break;
                case "arrowLeft":
                    canvas.drawLine(19f, 12f, 5f, 12f, strokePaint);
                    path.reset();
                    path.moveTo(11f, 6f); path.lineTo(5f, 12f); path.lineTo(11f, 18f);
                    canvas.drawPath(path, strokePaint);
                    break;
                case "rotateCcw":
                    path.reset();
                    path.moveTo(3.5f, 5.5f); path.lineTo(3.5f, 10.5f); path.lineTo(8.5f, 10.5f);
                    canvas.drawPath(path, strokePaint);
                    rect.set(4.5f, 4.5f, 20f, 20f);
                    canvas.drawArc(rect, -160f, 275f, false, strokePaint);
                    break;
                case "plus":
                    canvas.drawLine(12f, 5f, 12f, 19f, strokePaint);
                    canvas.drawLine(5f, 12f, 19f, 12f, strokePaint);
                    break;
                case "listChecks":
                    canvas.drawLine(11f, 6.5f, 20.5f, 6.5f, strokePaint);
                    canvas.drawLine(11f, 12.5f, 20.5f, 12.5f, strokePaint);
                    canvas.drawLine(11f, 18.5f, 20.5f, 18.5f, strokePaint);
                    path.reset(); path.moveTo(3.5f, 6.5f); path.lineTo(5.2f, 8.2f); path.lineTo(8f, 5f);
                    canvas.drawPath(path, strokePaint);
                    path.reset(); path.moveTo(3.5f, 12.5f); path.lineTo(5.2f, 14.2f); path.lineTo(8f, 11f);
                    canvas.drawPath(path, strokePaint);
                    canvas.drawCircle(5.5f, 18.5f, 1.3f, fillPaint);
                    break;
                case "download":
                    canvas.drawLine(12f, 3.5f, 12f, 15.5f, strokePaint);
                    path.reset(); path.moveTo(7.5f, 11f); path.lineTo(12f, 15.5f); path.lineTo(16.5f, 11f);
                    canvas.drawPath(path, strokePaint);
                    path.reset(); path.moveTo(4f, 16.5f); path.lineTo(4f, 20f); path.lineTo(20f, 20f); path.lineTo(20f, 16.5f);
                    canvas.drawPath(path, strokePaint);
                    break;
                case "upload":
                    canvas.drawLine(12f, 15.5f, 12f, 3.5f, strokePaint);
                    path.reset(); path.moveTo(7.5f, 8f); path.lineTo(12f, 3.5f); path.lineTo(16.5f, 8f);
                    canvas.drawPath(path, strokePaint);
                    path.reset(); path.moveTo(4f, 16.5f); path.lineTo(4f, 20f); path.lineTo(20f, 20f); path.lineTo(20f, 16.5f);
                    canvas.drawPath(path, strokePaint);
                    break;
                case "copy":
                    rect.set(8.5f, 8.5f, 19.5f, 19.5f);
                    canvas.drawRoundRect(rect, 2f, 2f, strokePaint);
                    path.reset(); path.moveTo(5.5f, 15.5f); path.lineTo(4.5f, 15.5f);
                    path.lineTo(4.5f, 4.5f); path.lineTo(15.5f, 4.5f); path.lineTo(15.5f, 5.5f);
                    canvas.drawPath(path, strokePaint);
                    break;
                case "bell":
                    path.reset();
                    path.moveTo(18f, 8.5f);
                    path.cubicTo(18f, 5.2f, 15.3f, 3f, 12f, 3f);
                    path.cubicTo(8.7f, 3f, 6f, 5.2f, 6f, 8.5f);
                    path.lineTo(5f, 15f); path.lineTo(3.5f, 17f);
                    path.lineTo(20.5f, 17f); path.lineTo(19f, 15f);
                    path.close();
                    canvas.drawPath(path, strokePaint);
                    canvas.drawLine(10f, 20.5f, 14f, 20.5f, strokePaint);
                    break;
                case "bellOff":
                    path.reset();
                    path.moveTo(18f, 13f); path.lineTo(18f, 8.5f);
                    path.cubicTo(18f, 5.2f, 15.3f, 3f, 12f, 3f);
                    path.cubicTo(10.5f, 3f, 9.2f, 3.5f, 8.2f, 4.3f);
                    canvas.drawPath(path, strokePaint);
                    path.reset();
                    path.moveTo(6f, 9f); path.lineTo(5f, 15f); path.lineTo(3.5f, 17f); path.lineTo(16.5f, 17f);
                    canvas.drawPath(path, strokePaint);
                    canvas.drawLine(3.5f, 3.5f, 20.5f, 20.5f, strokePaint);
                    break;
                case "chevronLeft":
                    path.reset(); path.moveTo(15f, 6f); path.lineTo(9f, 12f); path.lineTo(15f, 18f);
                    canvas.drawPath(path, strokePaint);
                    break;
                case "chevronRight":
                    path.reset(); path.moveTo(9f, 6f); path.lineTo(15f, 12f); path.lineTo(9f, 18f);
                    canvas.drawPath(path, strokePaint);
                    break;
                case "sparkles":
                    path.reset();
                    path.moveTo(12f, 2.5f); path.lineTo(14.2f, 9.8f); path.lineTo(21.5f, 12f);
                    path.lineTo(14.2f, 14.2f); path.lineTo(12f, 21.5f); path.lineTo(9.8f, 14.2f);
                    path.lineTo(2.5f, 12f); path.lineTo(9.8f, 9.8f); path.close();
                    canvas.drawPath(path, strokePaint);
                    break;
                case "settings": {
                    path.reset();
                    int teeth = 8;
                    float rOut = 9.5f;
                    float rIn = 7.0f;
                    for (int i = 0; i < teeth; i++) {
                        double a0 = Math.toRadians(i * 45.0 - 11.0);
                        double a1 = Math.toRadians(i * 45.0 + 11.0);
                        double a2 = Math.toRadians(i * 45.0 + 19.0);
                        double a3 = Math.toRadians(i * 45.0 + 26.0);
                        float x0 = 12f + (float) Math.cos(a0) * rOut;
                        float y0 = 12f + (float) Math.sin(a0) * rOut;
                        float x1 = 12f + (float) Math.cos(a1) * rOut;
                        float y1 = 12f + (float) Math.sin(a1) * rOut;
                        float x2 = 12f + (float) Math.cos(a2) * rIn;
                        float y2 = 12f + (float) Math.sin(a2) * rIn;
                        float x3 = 12f + (float) Math.cos(a3) * rIn;
                        float y3 = 12f + (float) Math.sin(a3) * rIn;
                        if (i == 0) path.moveTo(x0, y0);
                        else path.lineTo(x0, y0);
                        path.lineTo(x1, y1);
                        path.lineTo(x2, y2);
                        path.lineTo(x3, y3);
                    }
                    path.close();
                    strokePaint.setStrokeWidth(1.8f);
                    canvas.drawPath(path, strokePaint);
                    canvas.drawCircle(12f, 12f, 3.0f, strokePaint);
                    break;
                }
                case "cloud":
                    path.reset();
                    path.moveTo(6.5f, 18.5f);
                    path.lineTo(17.5f, 18.5f);
                    path.cubicTo(20.2f, 18.5f, 21.5f, 16.5f, 21.5f, 14.2f);
                    path.cubicTo(21.5f, 12.1f, 20f, 10.4f, 18f, 10.1f);
                    path.cubicTo(17.5f, 6.7f, 14.6f, 4.5f, 11.4f, 4.8f);
                    path.cubicTo(8.6f, 5.1f, 6.5f, 7.2f, 6.1f, 9.9f);
                    path.cubicTo(4f, 10.3f, 2.5f, 12f, 2.5f, 14.2f);
                    path.cubicTo(2.5f, 16.6f, 4.3f, 18.5f, 6.5f, 18.5f);
                    canvas.drawPath(path, strokePaint);
                    break;
                default:
                    canvas.drawCircle(12f, 12f, 7f, strokePaint);
                    break;
            }
            canvas.restore();
        }
    }

    static final class MaxWidthLinearLayout extends LinearLayout {
        private final int maxWidthPx;

        MaxWidthLinearLayout(Context ctx, int maxWidthDp) {
            super(ctx);
            this.maxWidthPx = UiHelper.dp(ctx, maxWidthDp);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            if (getResources().getConfiguration().screenWidthDp >= 720 && maxWidthPx > 0) {
                int mode = MeasureSpec.getMode(widthMeasureSpec);
                int size = MeasureSpec.getSize(widthMeasureSpec);
                if (mode != MeasureSpec.UNSPECIFIED && size > maxWidthPx) {
                    widthMeasureSpec = MeasureSpec.makeMeasureSpec(maxWidthPx, mode);
                }
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }
    }

    static final class MaxWidthHorizontalScrollView extends HorizontalScrollView {
        private final int maxWidthPx;

        MaxWidthHorizontalScrollView(Context ctx, int maxWidthDp) {
            super(ctx);
            this.maxWidthPx = UiHelper.dp(ctx, maxWidthDp);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            if (getResources().getConfiguration().screenWidthDp >= 720 && maxWidthPx > 0) {
                int mode = MeasureSpec.getMode(widthMeasureSpec);
                int size = MeasureSpec.getSize(widthMeasureSpec);
                if (mode != MeasureSpec.UNSPECIFIED && size > maxWidthPx) {
                    widthMeasureSpec = MeasureSpec.makeMeasureSpec(maxWidthPx, mode);
                }
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }
    }

    static final class UiHelper {
        static int dp(Context ctx, float dp) {
            return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, ctx.getResources().getDisplayMetrics()));
        }

        static GradientDrawable makeBox(int bgColor, int strokeColor, int strokePx, float radiusPx) {
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.RECTANGLE);
            gd.setColor(bgColor);
            if (strokePx > 0 && strokeColor != Color.TRANSPARENT) {
                gd.setStroke(strokePx, strokeColor);
            }
            gd.setCornerRadius(radiusPx);
            return gd;
        }

        static RippleDrawable makeRipple(int bgColor, int strokeColor, int strokePx, float radiusPx, ThemePalette pal) {
            GradientDrawable content = makeBox(bgColor, strokeColor, strokePx, radiusPx);
            GradientDrawable mask = makeBox(Color.WHITE, Color.TRANSPARENT, 0, radiusPx);
            int rippleColor = pal.isLight ? 0x1F221F22 : 0x29FCFCFA;
            return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
        }

        static void animatePress(View v) {
            if (v == null) return;
            v.animate().cancel();
            v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(75).setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(140)
                    .setInterpolator(new OvershootInterpolator(1.6f)).start())
                .start();
        }

        static void fadeSlideUp(View v, int delayMs) {
            if (v == null) return;
            v.setAlpha(0f);
            v.setTranslationY(dp(v.getContext(), 10));
            v.animate().alpha(1f).translationY(0f).setStartDelay(delayMs).setDuration(180)
                .setInterpolator(new DecelerateInterpolator()).start();
        }

        static FrameLayout makeIconButton(Context ctx, ThemePalette pal, String iconName, int fg,
                                          int bg, int border, int iconDp, float radiusDp, Runnable onClick) {
            FrameLayout fl = new FrameLayout(ctx);
            int strokePx = border != Color.TRANSPARENT ? dp(ctx, 1) : 0;
            fl.setBackground(makeRipple(bg, border, strokePx, dp(ctx, radiusDp), pal));
            fl.setClickable(true);
            fl.setFocusable(true);
            VectorIconView ic = new VectorIconView(ctx, iconName, fg);
            fl.addView(ic, new FrameLayout.LayoutParams(dp(ctx, iconDp), dp(ctx, iconDp), Gravity.CENTER));
            if (onClick != null) {
                fl.setOnClickListener(v -> {
                    animatePress(v);
                    onClick.run();
                });
            }
            return fl;
        }

        static LinearLayout makeChipButton(Context ctx, ThemePalette pal, String iconName, String label,
                                           int bg, int fg, int border, Runnable onClick) {
            boolean hasLabel = label != null && !label.isEmpty();
            LinearLayout pill = new LinearLayout(ctx);
            pill.setOrientation(LinearLayout.HORIZONTAL);
            pill.setGravity(Gravity.CENTER);
            int px = hasLabel ? dp(ctx, 11) : dp(ctx, 8);
            int py = hasLabel ? dp(ctx, 6) : dp(ctx, 8);
            pill.setPadding(px, py, px, py);
            int strokePx = border != Color.TRANSPARENT ? dp(ctx, 1) : 0;
            pill.setBackground(makeRipple(bg, border, strokePx, dp(ctx, 999), pal));
            pill.setClickable(true);
            pill.setFocusable(true);

            if (iconName != null) {
                VectorIconView ic = new VectorIconView(ctx, iconName, fg);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(ctx, 14), dp(ctx, 14));
                if (hasLabel) ilp.setMarginEnd(dp(ctx, 5));
                pill.addView(ic, ilp);
            }
            if (hasLabel) {
                TextView tv = new TextView(ctx);
                tv.setText(label);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                tv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                tv.setTextColor(fg);
                tv.setMaxLines(1);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                pill.addView(tv);
            }

            if (onClick != null) {
                pill.setOnClickListener(v -> {
                    animatePress(v);
                    onClick.run();
                });
            }
            return pill;
        }

        static LinearLayout makeRemovableChip(Context ctx, ThemePalette pal, String iconName, String label,
                                              int bg, int fg, int border, Runnable onClick) {
            LinearLayout pill = new LinearLayout(ctx);
            pill.setOrientation(LinearLayout.HORIZONTAL);
            pill.setGravity(Gravity.CENTER_VERTICAL);
            pill.setPadding(dp(ctx, 9), dp(ctx, 5), dp(ctx, 8), dp(ctx, 5));
            int strokePx = border != Color.TRANSPARENT ? dp(ctx, 1) : 0;
            pill.setBackground(makeRipple(bg, border, strokePx, dp(ctx, 999), pal));
            pill.setClickable(true);
            pill.setFocusable(true);

            if (iconName != null) {
                VectorIconView ic = new VectorIconView(ctx, iconName, fg);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(ctx, 13), dp(ctx, 13));
                ilp.setMarginEnd(dp(ctx, 4));
                pill.addView(ic, ilp);
            }
            TextView tv = new TextView(ctx);
            tv.setText(label);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            tv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            tv.setTextColor(fg);
            tv.setMaxLines(1);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            pill.addView(tv);

            VectorIconView closeIc = new VectorIconView(ctx, "x", fg);
            closeIc.setAlpha(0.78f);
            LinearLayout.LayoutParams xlp = new LinearLayout.LayoutParams(dp(ctx, 11.5f), dp(ctx, 11.5f));
            xlp.setMarginStart(dp(ctx, 5));
            pill.addView(closeIc, xlp);

            if (onClick != null) {
                pill.setOnClickListener(v -> {
                    animatePress(v);
                    onClick.run();
                });
            }
            return pill;
        }
    }

    static final class FlowLayout extends ViewGroup {
        private final int hGap;
        private final int vGap;

        FlowLayout(Context ctx, float hGapDp, float vGapDp) {
            super(ctx);
            this.hGap = UiHelper.dp(ctx, hGapDp);
            this.vGap = UiHelper.dp(ctx, vGapDp);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int maxW = MeasureSpec.getSize(widthMeasureSpec);
            int widthMode = MeasureSpec.getMode(widthMeasureSpec);
            int innerW = widthMode == MeasureSpec.UNSPECIFIED ? Integer.MAX_VALUE : Math.max(0, maxW - getPaddingLeft() - getPaddingRight());

            int x = 0;
            int y = 0;
            int rowH = 0;
            int usedW = 0;
            int count = getChildCount();

            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                measureChild(child, MeasureSpec.makeMeasureSpec(innerW, MeasureSpec.AT_MOST), heightMeasureSpec);
                int cw = child.getMeasuredWidth();
                int ch = child.getMeasuredHeight();
                if (x > 0 && x + cw > innerW) {
                    x = 0;
                    y += rowH + vGap;
                    rowH = 0;
                }
                x += cw + hGap;
                usedW = Math.max(usedW, x - hGap);
                rowH = Math.max(rowH, ch);
            }

            int totalH = y + rowH + getPaddingTop() + getPaddingBottom();
            int totalW = widthMode == MeasureSpec.EXACTLY ? maxW : Math.min(maxW, usedW + getPaddingLeft() + getPaddingRight());
            setMeasuredDimension(totalW, resolveSize(totalH, heightMeasureSpec));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int innerW = Math.max(0, r - l - getPaddingLeft() - getPaddingRight());
            int x = getPaddingLeft();
            int y = getPaddingTop();
            int rowH = 0;
            int count = getChildCount();

            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                int cw = child.getMeasuredWidth();
                int ch = child.getMeasuredHeight();
                if (x > getPaddingLeft() && (x - getPaddingLeft()) + cw > innerW) {
                    x = getPaddingLeft();
                    y += rowH + vGap;
                    rowH = 0;
                }
                child.layout(x, y, x + cw, y + ch);
                x += cw + hGap;
                rowH = Math.max(rowH, ch);
            }
        }
    }

    static final class DropdownEntry {
        final String id;
        final String label;
        final String icon;
        final int color;
        final boolean selected;

        DropdownEntry(String id, String label, String icon, int color, boolean selected) {
            this.id = id;
            this.label = label;
            this.icon = icon;
            this.color = color;
            this.selected = selected;
        }
    }

    interface DropdownListener {
        void onSelect(String id);
    }

    static final class ExpressiveDropdown {
        static void show(View anchor, ThemePalette pal, List<DropdownEntry> entries, DropdownListener listener) {
            if (anchor == null || !anchor.isAttachedToWindow()) return;
            Context ctx = anchor.getContext();
            if (ctx instanceof Activity) {
                Activity act = (Activity) ctx;
                if (act.isFinishing() || act.isDestroyed()) return;
            }
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            int pad = UiHelper.dp(ctx, 8);
            card.setPadding(pad, pad, pad, pad);
            card.setBackground(UiHelper.makeBox(pal.bgModal, pal.borderDefault, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 20)));
            card.setElevation(UiHelper.dp(ctx, 12));

            PopupWindow popup = new PopupWindow(card, UiHelper.dp(ctx, 224), ViewGroup.LayoutParams.WRAP_CONTENT, true);
            popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            popup.setOutsideTouchable(true);
            popup.setElevation(UiHelper.dp(ctx, 12));

            for (DropdownEntry entry : entries) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                int rpx = UiHelper.dp(ctx, 12);
                int rpy = UiHelper.dp(ctx, 10);
                row.setPadding(rpx, rpy, rpx, rpy);
                int rowBg = entry.selected ? pal.bgSurfaceActive : Color.TRANSPARENT;
                row.setBackground(UiHelper.makeRipple(rowBg, Color.TRANSPARENT, 0, UiHelper.dp(ctx, 14), pal));
                row.setClickable(true);

                int fg = entry.color != 0 ? entry.color : pal.textPrimary;
                if (entry.icon != null) {
                    VectorIconView ic = new VectorIconView(ctx, entry.icon, fg);
                    LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(UiHelper.dp(ctx, 17), UiHelper.dp(ctx, 17));
                    ilp.setMarginEnd(UiHelper.dp(ctx, 10));
                    row.addView(ic, ilp);
                }

                TextView tv = new TextView(ctx);
                tv.setText(entry.label);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                tv.setTypeface(Typeface.create(Typeface.DEFAULT, entry.selected ? Typeface.BOLD : Typeface.NORMAL));
                tv.setTextColor(fg);
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                row.addView(tv, tlp);

                if (entry.selected) {
                    VectorIconView chk = new VectorIconView(ctx, "check", pal.monoYellow);
                    row.addView(chk, new LinearLayout.LayoutParams(UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 16)));
                }

                row.setOnClickListener(v -> {
                    UiHelper.animatePress(v);
                    popup.dismiss();
                    if (listener != null) listener.onSelect(entry.id);
                });
                card.addView(row);
            }

            card.setAlpha(0f);
            card.setScaleX(0.92f);
            card.setScaleY(0.92f);
            try {
                int popupW = UiHelper.dp(ctx, 224);
                int screenW = ctx.getResources().getDisplayMetrics().widthPixels;
                int margin = UiHelper.dp(ctx, 12);
                int[] loc = new int[2];
                anchor.getLocationOnScreen(loc);
                int desiredX = loc[0] + anchor.getWidth() - popupW;
                int clampedX = Math.max(margin, Math.min(screenW - popupW - margin, desiredX));
                int xOff = clampedX - loc[0];
                popup.showAsDropDown(anchor, xOff, UiHelper.dp(ctx, 6));
                card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(150)
                    .setInterpolator(new DecelerateInterpolator()).start();
            } catch (Exception ignored) {}
        }
    }

    static final class ExpressiveSwitch extends View {
        private boolean checked;
        private float progress;
        private ThemePalette pal;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private ValueAnimator anim;

        ExpressiveSwitch(Context ctx, ThemePalette pal, boolean initial) {
            super(ctx);
            this.pal = pal;
            this.checked = initial;
            this.progress = initial ? 1f : 0f;
            setClickable(true);
            setFocusable(true);
        }

        void setChecked(boolean val, boolean animate) {
            if (this.checked == val && !animate) return;
            this.checked = val;
            if (anim != null) anim.cancel();
            if (!animate) {
                progress = val ? 1f : 0f;
                invalidate();
                return;
            }
            anim = ValueAnimator.ofFloat(progress, val ? 1f : 0f);
            anim.setDuration(180);
            anim.setInterpolator(new DecelerateInterpolator());
            anim.addUpdateListener(a -> {
                progress = (float) a.getAnimatedValue();
                invalidate();
            });
            anim.start();
        }

        void updatePalette(ThemePalette pal) {
            this.pal = pal;
            invalidate();
        }

        boolean isChecked() {
            return checked;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            setMeasuredDimension(UiHelper.dp(getContext(), 50), UiHelper.dp(getContext(), 30));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float r = h / 2f;
            int trackOff = pal.bgSurfaceActive;
            int trackOn = pal.monoYellow;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(blendColors(trackOff, trackOn, progress));
            canvas.drawRoundRect(0, 0, w, h, r, r, paint);

            if (!checked) {
                float strokeW = UiHelper.dp(getContext(), 1.5f);
                float half = strokeW / 2f;
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(strokeW);
                paint.setColor(pal.borderDefault);
                canvas.drawRoundRect(half, half, w - half, h - half, r - half, r - half, paint);
            }

            float thumbRadius = UiHelper.dp(getContext(), 9.5f + progress * 1.5f);
            float minX = r;
            float maxX = w - r;
            float cx = minX + (maxX - minX) * progress;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(checked ? (pal.isLight ? 0xFFFFFFFF : 0xFF1E1C1F) : pal.textMuted);
            canvas.drawCircle(cx, h / 2f, thumbRadius, paint);
        }

        private static int blendColors(int c1, int c2, float ratio) {
            float inv = 1f - ratio;
            int a = Math.round(Color.alpha(c1) * inv + Color.alpha(c2) * ratio);
            int r = Math.round(Color.red(c1) * inv + Color.red(c2) * ratio);
            int g = Math.round(Color.green(c1) * inv + Color.green(c2) * ratio);
            int b = Math.round(Color.blue(c1) * inv + Color.blue(c2) * ratio);
            return Color.argb(a, r, g, b);
        }
    }

    static final class DatePickerView extends LinearLayout {
        interface OnDateSelectedListener {
            void onDateSelected(String dateStr);
        }

        private final ThemePalette pal;
        private int viewYear;
        private int viewMonth0;
        private String selectedDate;
        private final OnDateSelectedListener listener;
        private TextView monthLabel;
        private LinearLayout gridContainer;

        DatePickerView(Context ctx, ThemePalette pal, String initialDate, OnDateSelectedListener listener) {
            super(ctx);
            this.pal = pal;
            this.selectedDate = initialDate;
            this.listener = listener;
            Calendar cal = DateUtils.parseDateCal(initialDate);
            if (cal == null) cal = Calendar.getInstance();
            this.viewYear = cal.get(Calendar.YEAR);
            this.viewMonth0 = cal.get(Calendar.MONTH);
            setOrientation(VERTICAL);
            buildUi();
        }

        private void buildUi() {
            Context ctx = getContext();
            removeAllViews();

            // Quick shortcut row
            HorizontalScrollView qScroll = new HorizontalScrollView(ctx);
            qScroll.setHorizontalScrollBarEnabled(false);
            LinearLayout qRow = new LinearLayout(ctx);
            qRow.setOrientation(HORIZONTAL);
            int gap = UiHelper.dp(ctx, 6);

            String today = DateUtils.todayStr();
            String tomorrow = DateUtils.addDays(today, 1);
            Calendar now = Calendar.getInstance();
            int curDow = DateUtils.getDow(now);
            int monDiff = (1 - curDow + 7) % 7;
            if (monDiff == 0) monDiff = 7;
            String nextMon = DateUtils.addDays(today, monDiff);

            addQuickChip(qRow, "Hoje", today, gap);
            addQuickChip(qRow, "Amanhã", tomorrow, gap);
            addQuickChip(qRow, "Próx. segunda", nextMon, gap);
            if (selectedDate != null) {
                LinearLayout clr = UiHelper.makeChipButton(ctx, pal, "x", "Sem data",
                    pal.monoRedSoft, pal.monoRed, pal.monoRedBorder, () -> selectDate(null));
                qRow.addView(clr);
            }
            qScroll.addView(qRow);
            LinearLayout.LayoutParams qlp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            qlp.bottomMargin = UiHelper.dp(ctx, 10);
            addView(qScroll, qlp);

            // Month header
            LinearLayout header = new LinearLayout(ctx);
            header.setOrientation(HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);

            View prevBtn = makeNavArrow("chevronLeft", () -> {
                viewMonth0--;
                if (viewMonth0 < 0) { viewMonth0 = 11; viewYear--; }
                renderGrid();
            });
            header.addView(prevBtn, new LayoutParams(UiHelper.dp(ctx, 36), UiHelper.dp(ctx, 36)));

            monthLabel = new TextView(ctx);
            monthLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
            monthLabel.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            monthLabel.setTextColor(pal.textPrimary);
            monthLabel.setGravity(Gravity.CENTER);
            header.addView(monthLabel, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            View nextBtn = makeNavArrow("chevronRight", () -> {
                viewMonth0++;
                if (viewMonth0 > 11) { viewMonth0 = 0; viewYear++; }
                renderGrid();
            });
            header.addView(nextBtn, new LayoutParams(UiHelper.dp(ctx, 36), UiHelper.dp(ctx, 36)));
            addView(header);

            // Weekday row
            LinearLayout wdRow = new LinearLayout(ctx);
            wdRow.setOrientation(HORIZONTAL);
            wdRow.setPadding(0, UiHelper.dp(ctx, 8), 0, UiHelper.dp(ctx, 4));
            for (String wd : DateUtils.WEEKDAY_NAMES_SHORT) {
                TextView tv = new TextView(ctx);
                tv.setText(wd);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                tv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                tv.setTextColor(pal.textMuted);
                tv.setGravity(Gravity.CENTER);
                wdRow.addView(tv, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            addView(wdRow);

            gridContainer = new LinearLayout(ctx);
            gridContainer.setOrientation(VERTICAL);
            addView(gridContainer);
            renderGrid();
        }

        private void addQuickChip(LinearLayout parent, String label, String dateVal, int marginEnd) {
            boolean active = dateVal.equals(selectedDate);
            LinearLayout chip = UiHelper.makeChipButton(getContext(), pal, null, label,
                active ? pal.monoYellowSoft : pal.bgInput,
                active ? pal.monoYellow : pal.textSecondary,
                active ? pal.monoYellowBorder : pal.borderSubtle,
                () -> selectDate(dateVal));
            LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(marginEnd);
            parent.addView(chip, lp);
        }

        private View makeNavArrow(String icon, Runnable action) {
            FrameLayout fl = new FrameLayout(getContext());
            fl.setBackground(UiHelper.makeRipple(pal.bgInput, pal.borderSubtle, UiHelper.dp(getContext(), 1), UiHelper.dp(getContext(), 12), pal));
            VectorIconView ic = new VectorIconView(getContext(), icon, pal.textPrimary);
            FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(UiHelper.dp(getContext(), 18), UiHelper.dp(getContext(), 18), Gravity.CENTER);
            fl.addView(ic, ilp);
            fl.setOnClickListener(v -> {
                UiHelper.animatePress(v);
                action.run();
            });
            return fl;
        }

        private void selectDate(String d) {
            this.selectedDate = d;
            if (d != null) {
                Calendar c = DateUtils.parseDateCal(d);
                if (c != null) {
                    viewYear = c.get(Calendar.YEAR);
                    viewMonth0 = c.get(Calendar.MONTH);
                }
            }
            buildUi();
            if (listener != null) listener.onDateSelected(d);
        }

        private void renderGrid() {
            Context ctx = getContext();
            monthLabel.setText(DateUtils.formatMonthYear(viewYear, viewMonth0));
            gridContainer.removeAllViews();
            List<DateUtils.CalendarDay> days = DateUtils.getCalendarMonthDays(viewYear, viewMonth0);
            int rows = days.size() / 7;
            for (int r = 0; r < rows; r++) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                for (int c = 0; c < 7; c++) {
                    DateUtils.CalendarDay day = days.get(r * 7 + c);
                    boolean isSel = day.dateStr.equals(selectedDate);
                    DateUtils.HolidayInfo hInfo = DateUtils.getHolidayInfo(day.dateStr);
                    boolean isHol = hInfo != null;
                    FrameLayout cell = new FrameLayout(ctx);
                    int cellH = UiHelper.dp(ctx, 38);
                    LayoutParams clp = new LayoutParams(0, cellH, 1f);
                    clp.setMargins(UiHelper.dp(ctx, 2), UiHelper.dp(ctx, 2), UiHelper.dp(ctx, 2), UiHelper.dp(ctx, 2));

                    int bg = isSel ? pal.accentBtnBg : (day.isToday ? pal.monoYellowSoft : (isHol ? pal.monoPurpleSoft : Color.TRANSPARENT));
                    int border = isSel ? Color.TRANSPARENT : (isHol ? pal.monoPurpleBorder : (day.isToday ? pal.monoYellowBorder : Color.TRANSPARENT));
                    cell.setBackground(UiHelper.makeRipple(bg, border, border != Color.TRANSPARENT ? UiHelper.dp(ctx, 1) : 0, UiHelper.dp(ctx, 12), pal));
                    if (isHol) cell.setContentDescription(hInfo.name + (hInfo.isNational ? " (Feriado nacional)" : " (Data comemorativa)"));

                    TextView num = new TextView(ctx);
                    num.setText(String.valueOf(day.dayNumber));
                    num.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                    num.setTypeface(Typeface.create(Typeface.DEFAULT, (isSel || day.isToday || isHol) ? Typeface.BOLD : Typeface.NORMAL));
                    int fg = isSel ? pal.accentBtnFg : (isHol ? pal.monoPurple : (day.isToday ? pal.monoYellow : (day.isCurrentMonth ? pal.textPrimary : pal.textDim)));
                    num.setTextColor(fg);
                    num.setGravity(Gravity.CENTER);
                    cell.addView(num, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

                    cell.setOnClickListener(v -> {
                        UiHelper.animatePress(v);
                        selectDate(day.dateStr);
                    });
                    row.addView(cell, clp);
                }
                gridContainer.addView(row);
            }
        }
    }

    static final class ModalDialogs {
        static boolean canShow(Context ctx) {
            if (ctx instanceof Activity) {
                Activity act = (Activity) ctx;
                return !act.isFinishing() && !act.isDestroyed();
            }
            return ctx != null;
        }

        static void showSafely(Context ctx, Dialog d) {
            if (d == null || !canShow(ctx)) return;
            try {
                d.show();
            } catch (Exception ignored) {}
        }

        static Dialog createExpressiveDialog(Context ctx, ThemePalette pal, String title, View bodyView, boolean wide) {
            Dialog d = new Dialog(ctx);
            d.requestWindowFeature(Window.FEATURE_NO_TITLE);
            Window win = d.getWindow();
            if (win != null) {
                win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                win.setDimAmount(0.55f);
                win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            }

            FrameLayout wrapper = new FrameLayout(ctx);
            int m = UiHelper.dp(ctx, 16);
            wrapper.setPadding(m, m, m, m);

            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            int pad = UiHelper.dp(ctx, 20);
            card.setPadding(pad, pad, pad, pad);
            card.setBackground(UiHelper.makeBox(pal.bgModal, pal.borderDefault, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 24)));
            card.setElevation(UiHelper.dp(ctx, 16));

            if (title != null && !title.isEmpty()) {
                LinearLayout top = new LinearLayout(ctx);
                top.setOrientation(LinearLayout.HORIZONTAL);
                top.setGravity(Gravity.CENTER_VERTICAL);
                TextView tv = new TextView(ctx);
                tv.setText(title);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
                tv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                tv.setTextColor(pal.textPrimary);
                top.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                FrameLayout closeBtn = new FrameLayout(ctx);
                closeBtn.setBackground(UiHelper.makeRipple(pal.bgInput, Color.TRANSPARENT, 0, UiHelper.dp(ctx, 14), pal));
                VectorIconView xIc = new VectorIconView(ctx, "x", pal.textMuted);
                closeBtn.addView(xIc, new FrameLayout.LayoutParams(UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 16), Gravity.CENTER));
                closeBtn.setOnClickListener(v -> d.dismiss());
                top.addView(closeBtn, new LinearLayout.LayoutParams(UiHelper.dp(ctx, 32), UiHelper.dp(ctx, 32)));

                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                tlp.bottomMargin = UiHelper.dp(ctx, 14);
                card.addView(top, tlp);
            }

            ScrollView sv = new ScrollView(ctx);
            sv.setVerticalScrollBarEnabled(false);
            sv.addView(bodyView);
            card.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            int maxW = Math.max(UiHelper.dp(ctx, 240), Math.min(ctx.getResources().getDisplayMetrics().widthPixels - UiHelper.dp(ctx, 24),
                UiHelper.dp(ctx, wide ? 460 : 380)));
            wrapper.addView(card, new FrameLayout.LayoutParams(maxW, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            d.setContentView(wrapper);

            card.setAlpha(0f);
            card.setScaleX(0.94f);
            card.setScaleY(0.94f);
            d.setOnShowListener(di -> card.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(170).setInterpolator(new DecelerateInterpolator()).start());
            return d;
        }

        interface OnPriorityPicked {
            void onPick(String priority);
        }

        static void showPriorityDialog(Context ctx, ThemePalette pal, String currentPriority, OnPriorityPicked cb) {
            LinearLayout body = new LinearLayout(ctx);
            body.setOrientation(LinearLayout.VERTICAL);
            final Dialog[] holder = new Dialog[1];

            String[][] items = {
                {"high", "Alta prioridade", "Urgente (:3)"},
                {"medium", "Média prioridade", "Importante (:2)"},
                {"low", "Baixa prioridade", "Padrão (:1)"}
            };

            for (int i = 0; i < items.length; i++) {
                String val = items[i][0];
                String name = items[i][1];
                String hint = items[i][2];
                boolean active = val.equals(currentPriority);
                int col = pal.priorityColor(val);
                int soft = pal.prioritySoft(val);
                int border = pal.priorityBorder(val);

                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                int px = UiHelper.dp(ctx, 14);
                int py = UiHelper.dp(ctx, 12);
                row.setPadding(px, py, px, py);
                row.setBackground(UiHelper.makeRipple(active ? soft : pal.bgInput, active ? border : pal.borderSubtle,
                    UiHelper.dp(ctx, active ? 1.5f : 1f), UiHelper.dp(ctx, 16), pal));

                VectorIconView flag = new VectorIconView(ctx, "flag", col);
                LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 18));
                flp.setMarginEnd(UiHelper.dp(ctx, 12));
                row.addView(flag, flp);

                LinearLayout txtCol = new LinearLayout(ctx);
                txtCol.setOrientation(LinearLayout.VERTICAL);
                TextView t1 = new TextView(ctx);
                t1.setText(name);
                t1.setTextColor(active ? col : pal.textPrimary);
                t1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
                t1.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                txtCol.addView(t1);

                TextView t2 = new TextView(ctx);
                t2.setText(hint);
                t2.setTextColor(pal.textMuted);
                t2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                txtCol.addView(t2);
                row.addView(txtCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                if (active) {
                    VectorIconView chk = new VectorIconView(ctx, "check", col);
                    row.addView(chk, new LinearLayout.LayoutParams(UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 18)));
                }

                row.setOnClickListener(v -> {
                    UiHelper.animatePress(v);
                    holder[0].dismiss();
                    cb.onPick(val);
                });

                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i < items.length - 1) rlp.bottomMargin = UiHelper.dp(ctx, 8);
                body.addView(row, rlp);
            }

            holder[0] = createExpressiveDialog(ctx, pal, "Prioridade", body, false);
            showSafely(ctx, holder[0]);
        }

        interface OnTagsUpdated {
            void onSave(List<String> selectedTagIds);
        }

        static void showTagsDialog(Context ctx, ThemePalette pal, TaskStore store, List<String> initialTagIds, OnTagsUpdated cb) {
            final Set<String> selected = new LinkedHashSet<>(initialTagIds);
            LinearLayout body = new LinearLayout(ctx);
            body.setOrientation(LinearLayout.VERTICAL);
            final Dialog[] holder = new Dialog[1];

            LinearLayout createRow = new LinearLayout(ctx);
            createRow.setOrientation(LinearLayout.HORIZONTAL);
            createRow.setGravity(Gravity.CENTER_VERTICAL);

            EditText input = new EditText(ctx);
            input.setHint("Nova tag (ex: trabalho)");
            input.setHintTextColor(pal.textDim);
            input.setTextColor(pal.textPrimary);
            input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            input.setSingleLine(true);
            input.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10));
            input.setBackground(UiHelper.makeBox(pal.bgInput, pal.borderSubtle, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14)));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            ilp.setMarginEnd(UiHelper.dp(ctx, 8));
            createRow.addView(input, ilp);

            LinearLayout listWrap = new LinearLayout(ctx);
            listWrap.setOrientation(LinearLayout.VERTICAL);

            Runnable[] renderList = new Runnable[1];
            renderList[0] = () -> {
                listWrap.removeAllViews();
                List<TagItem> allTags;
                synchronized (DATA_LOCK) {
                    allTags = new ArrayList<>(store.tags);
                }
                if (allTags.isEmpty()) {
                    TextView empty = new TextView(ctx);
                    empty.setText("Nenhuma tag criada ainda.");
                    empty.setTextColor(pal.textMuted);
                    empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                    empty.setPadding(0, UiHelper.dp(ctx, 8), 0, UiHelper.dp(ctx, 8));
                    listWrap.addView(empty);
                    return;
                }
                for (TagItem tg : allTags) {
                    boolean active = selected.contains(tg.id);
                    LinearLayout row = new LinearLayout(ctx);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 10));
                    row.setBackground(UiHelper.makeRipple(active ? pal.monoPurpleSoft : pal.bgInput,
                        active ? pal.monoPurpleBorder : pal.borderSubtle, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14), pal));

                    VectorIconView ic = new VectorIconView(ctx, "tag", active ? pal.monoPurple : pal.textMuted);
                    LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 16));
                    icLp.setMarginEnd(UiHelper.dp(ctx, 10));
                    row.addView(ic, icLp);

                    TextView tv = new TextView(ctx);
                    tv.setText("#" + tg.name);
                    tv.setTextColor(active ? pal.monoPurple : pal.textPrimary);
                    tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                    tv.setTypeface(Typeface.create(Typeface.DEFAULT, active ? Typeface.BOLD : Typeface.NORMAL));
                    row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    if (active) {
                        VectorIconView chk = new VectorIconView(ctx, "check", pal.monoPurple);
                        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 16));
                        clp.setMarginEnd(UiHelper.dp(ctx, 8));
                        row.addView(chk, clp);
                    }

                    FrameLayout delBtn = new FrameLayout(ctx);
                    delBtn.setBackground(UiHelper.makeRipple(Color.TRANSPARENT, Color.TRANSPARENT, 0, UiHelper.dp(ctx, 10), pal));
                    delBtn.addView(new VectorIconView(ctx, "trash", pal.textDim),
                        new FrameLayout.LayoutParams(UiHelper.dp(ctx, 15), UiHelper.dp(ctx, 15), Gravity.CENTER));
                    delBtn.setOnClickListener(v -> {
                        selected.remove(tg.id);
                        store.deleteTag(ctx, tg.id);
                        renderList[0].run();
                    });
                    row.addView(delBtn, new LinearLayout.LayoutParams(UiHelper.dp(ctx, 28), UiHelper.dp(ctx, 28)));

                    row.setOnClickListener(v -> {
                        UiHelper.animatePress(v);
                        if (selected.contains(tg.id)) selected.remove(tg.id);
                        else selected.add(tg.id);
                        renderList[0].run();
                    });

                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rlp.bottomMargin = UiHelper.dp(ctx, 6);
                    listWrap.addView(row, rlp);
                }
            };

            LinearLayout addBtn = UiHelper.makeChipButton(ctx, pal, "plus", "Criar", pal.monoPurpleSoft, pal.monoPurple, pal.monoPurpleBorder, () -> {
                String name = input.getText().toString().trim().replaceFirst("^#+", "");
                if (!name.isEmpty()) {
                    TagItem created = store.ensureTag(ctx, name);
                    if (created != null) selected.add(created.id);
                    input.setText("");
                    renderList[0].run();
                }
            });
            createRow.addView(addBtn);

            LinearLayout.LayoutParams crlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            crlp.bottomMargin = UiHelper.dp(ctx, 12);
            body.addView(createRow, crlp);
            body.addView(listWrap);

            renderList[0].run();

            LinearLayout footer = new LinearLayout(ctx);
            footer.setOrientation(LinearLayout.HORIZONTAL);
            footer.setGravity(Gravity.END);
            LinearLayout doneBtn = UiHelper.makeChipButton(ctx, pal, "check", "Aplicar",
                pal.accentBtnBg, pal.accentBtnFg, Color.TRANSPARENT, () -> {
                    holder[0].dismiss();
                    cb.onSave(new ArrayList<>(selected));
                });
            doneBtn.setPadding(UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 10));
            footer.addView(doneBtn);
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.topMargin = UiHelper.dp(ctx, 12);
            body.addView(footer, flp);

            holder[0] = createExpressiveDialog(ctx, pal, "Tags", body, false);
            showSafely(ctx, holder[0]);
        }

        interface OnStepsUpdated {
            void onSave(List<StepItem> steps);
        }

        static void showStepsDialog(Context ctx, ThemePalette pal, List<StepItem> initialSteps, OnStepsUpdated cb) {
            final List<StepItem> list = new ArrayList<>();
            for (StepItem s : initialSteps) list.add(s.copy());

            LinearLayout body = new LinearLayout(ctx);
            body.setOrientation(LinearLayout.VERTICAL);
            final Dialog[] holder = new Dialog[1];

            LinearLayout addRow = new LinearLayout(ctx);
            addRow.setOrientation(LinearLayout.HORIZONTAL);
            addRow.setGravity(Gravity.CENTER_VERTICAL);

            EditText input = new EditText(ctx);
            input.setHint("Adicionar etapa...");
            input.setHintTextColor(pal.textDim);
            input.setTextColor(pal.textPrimary);
            input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            input.setSingleLine(true);
            input.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10));
            input.setBackground(UiHelper.makeBox(pal.bgInput, pal.borderSubtle, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14)));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            ilp.setMarginEnd(UiHelper.dp(ctx, 8));
            addRow.addView(input, ilp);

            LinearLayout stepsWrap = new LinearLayout(ctx);
            stepsWrap.setOrientation(LinearLayout.VERTICAL);

            Runnable[] renderSteps = new Runnable[1];
            renderSteps[0] = () -> {
                stepsWrap.removeAllViews();
                if (list.isEmpty()) {
                    TextView emp = new TextView(ctx);
                    emp.setText("Nenhuma etapa adicionada.");
                    emp.setTextColor(pal.textMuted);
                    emp.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                    emp.setPadding(0, UiHelper.dp(ctx, 8), 0, UiHelper.dp(ctx, 8));
                    stepsWrap.addView(emp);
                    return;
                }
                for (int i = 0; i < list.size(); i++) {
                    final int idx = i;
                    StepItem st = list.get(i);
                    LinearLayout row = new LinearLayout(ctx);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 9), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 9));
                    row.setBackground(UiHelper.makeBox(pal.bgInput, pal.borderSubtle, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14)));

                    TextView num = new TextView(ctx);
                    num.setText((idx + 1) + ".");
                    num.setTextColor(pal.monoCyan);
                    num.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                    num.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                    LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    nlp.setMarginEnd(UiHelper.dp(ctx, 8));
                    row.addView(num, nlp);

                    TextView tv = new TextView(ctx);
                    tv.setText(st.title);
                    tv.setTextColor(st.completed ? pal.textDim : pal.textPrimary);
                    tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                    row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    FrameLayout delBtn = new FrameLayout(ctx);
                    delBtn.setBackground(UiHelper.makeRipple(Color.TRANSPARENT, Color.TRANSPARENT, 0, UiHelper.dp(ctx, 10), pal));
                    delBtn.addView(new VectorIconView(ctx, "x", pal.textMuted),
                        new FrameLayout.LayoutParams(UiHelper.dp(ctx, 15), UiHelper.dp(ctx, 15), Gravity.CENTER));
                    delBtn.setOnClickListener(v -> {
                        list.remove(idx);
                        renderSteps[0].run();
                    });
                    row.addView(delBtn, new LinearLayout.LayoutParams(UiHelper.dp(ctx, 28), UiHelper.dp(ctx, 28)));

                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rlp.bottomMargin = UiHelper.dp(ctx, 6);
                    stepsWrap.addView(row, rlp);
                }
            };

            Runnable addAction = () -> {
                String txt = input.getText().toString().trim();
                if (!txt.isEmpty()) {
                    list.add(new StepItem(uid("step"), txt, false));
                    input.setText("");
                    renderSteps[0].run();
                }
            };
            input.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_DONE || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                    addAction.run();
                    return true;
                }
                return false;
            });

            LinearLayout addBtn = UiHelper.makeChipButton(ctx, pal, "plus", "Adicionar", pal.monoCyanSoft, pal.monoCyan, pal.monoCyanBorder, addAction);
            addRow.addView(addBtn);

            LinearLayout.LayoutParams arlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            arlp.bottomMargin = UiHelper.dp(ctx, 12);
            body.addView(addRow, arlp);
            body.addView(stepsWrap);
            renderSteps[0].run();

            LinearLayout footer = new LinearLayout(ctx);
            footer.setGravity(Gravity.END);
            LinearLayout doneBtn = UiHelper.makeChipButton(ctx, pal, "check", "Salvar etapas",
                pal.accentBtnBg, pal.accentBtnFg, Color.TRANSPARENT, () -> {
                    String trailing = input.getText().toString().trim();
                    if (!trailing.isEmpty()) list.add(new StepItem(uid("step"), trailing, false));
                    holder[0].dismiss();
                    cb.onSave(list);
                });
            doneBtn.setPadding(UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 10));
            footer.addView(doneBtn);
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.topMargin = UiHelper.dp(ctx, 12);
            body.addView(footer, flp);

            holder[0] = createExpressiveDialog(ctx, pal, "Etapas da Tarefa", body, false);
            showSafely(ctx, holder[0]);
        }

        interface OnSchedulePicked {
            void onSave(String dueDate, String dueTime, RecurrenceSpec recurrence);
        }

        static void showScheduleDialog(Context ctx, ThemePalette pal, String initDate, String initTime,
                                       RecurrenceSpec initRec, OnSchedulePicked cb) {
            final String[] selDate = {initDate};
            final String[] selTime = {initTime};
            final RecurrenceSpec[] selRec = {initRec != null ? initRec.copy() : null};
            final Dialog[] holder = new Dialog[1];

            LinearLayout body = new LinearLayout(ctx);
            body.setOrientation(LinearLayout.VERTICAL);

            DatePickerView picker = new DatePickerView(ctx, pal, initDate, d -> selDate[0] = d);
            body.addView(picker);

            // Divider
            View div1 = new View(ctx);
            div1.setBackgroundColor(pal.borderSubtle);
            LinearLayout.LayoutParams d1lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(ctx, 1));
            d1lp.setMargins(0, UiHelper.dp(ctx, 12), 0, UiHelper.dp(ctx, 12));
            body.addView(div1, d1lp);

            // Time Row
            LinearLayout timeRow = new LinearLayout(ctx);
            timeRow.setOrientation(LinearLayout.HORIZONTAL);
            timeRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView timeLabel = new TextView(ctx);
            timeLabel.setText("Horário");
            timeLabel.setTextColor(pal.textPrimary);
            timeLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            timeLabel.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            timeRow.addView(timeLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            LinearLayout timeActions = new LinearLayout(ctx);
            timeActions.setOrientation(LinearLayout.HORIZONTAL);
            timeActions.setGravity(Gravity.CENTER_VERTICAL);
            timeRow.addView(timeActions);
            body.addView(timeRow);

            // Recurrence Row + Custom Weekday Bar
            LinearLayout recRow = new LinearLayout(ctx);
            recRow.setOrientation(LinearLayout.HORIZONTAL);
            recRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rrlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rrlp.topMargin = UiHelper.dp(ctx, 12);

            TextView recTitle = new TextView(ctx);
            recTitle.setText("Repetir");
            recTitle.setTextColor(pal.textPrimary);
            recTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            recTitle.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            recRow.addView(recTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            LinearLayout recDropAnchor = new LinearLayout(ctx);
            recDropAnchor.setOrientation(LinearLayout.HORIZONTAL);
            recDropAnchor.setGravity(Gravity.CENTER_VERTICAL);
            recRow.addView(recDropAnchor);
            body.addView(recRow, rrlp);

            LinearLayout customDaysRow = new LinearLayout(ctx);
            customDaysRow.setOrientation(LinearLayout.HORIZONTAL);
            customDaysRow.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams cdl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cdl.topMargin = UiHelper.dp(ctx, 10);
            body.addView(customDaysRow, cdl);

            LinearLayout exceptionsWrap = new LinearLayout(ctx);
            exceptionsWrap.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams exlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            exlp.topMargin = UiHelper.dp(ctx, 12);
            body.addView(exceptionsWrap, exlp);

            Runnable[] refreshSubControls = new Runnable[1];
            refreshSubControls[0] = () -> {
                timeActions.removeAllViews();
                String tLabel = selTime[0] != null ? selTime[0] : "Definir horário";
                LinearLayout tBtn = UiHelper.makeChipButton(ctx, pal, "clock", tLabel,
                    selTime[0] != null ? pal.monoCyanSoft : pal.bgInput,
                    selTime[0] != null ? pal.monoCyan : pal.textSecondary,
                    selTime[0] != null ? pal.monoCyanBorder : pal.borderSubtle, () -> {
                        int initH = 9, initM = 0;
                        if (selTime[0] != null && selTime[0].matches("\\d{2}:\\d{2}")) {
                            initH = Integer.parseInt(selTime[0].substring(0, 2));
                            initM = Integer.parseInt(selTime[0].substring(3, 5));
                        }
                        int dialogTheme = pal.isLight
                            ? android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
                            : android.R.style.Theme_DeviceDefault_Dialog_Alert;
                        TimePickerDialog tpd = new TimePickerDialog(ctx, dialogTheme, (view, h, m) -> {
                            selTime[0] = DateUtils.pad2(h) + ":" + DateUtils.pad2(m);
                            if (selDate[0] == null) selDate[0] = DateUtils.todayStr();
                            refreshSubControls[0].run();
                        }, initH, initM, true);
                        showSafely(ctx, tpd);
                    });
                timeActions.addView(tBtn);
                if (selTime[0] != null) {
                    FrameLayout clr = UiHelper.makeIconButton(ctx, pal, "x", pal.monoRed,
                        pal.monoRedSoft, pal.monoRedBorder, 14, 999f, () -> {
                            selTime[0] = null;
                            refreshSubControls[0].run();
                        });
                    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(UiHelper.dp(ctx, 30), UiHelper.dp(ctx, 30));
                    clp.setMarginStart(UiHelper.dp(ctx, 6));
                    timeActions.addView(clr, clp);
                }

                recDropAnchor.removeAllViews();
                String rLbl = selRec[0] != null ? DateUtils.getRecurrenceLabel(selRec[0]) : "Não repetir";
                LinearLayout rBtn = UiHelper.makeChipButton(ctx, pal, "repeat", rLbl != null ? rLbl : "Não repetir",
                    selRec[0] != null ? pal.monoGreenSoft : pal.bgInput,
                    selRec[0] != null ? pal.monoGreen : pal.textSecondary,
                    selRec[0] != null ? pal.monoGreenBorder : pal.borderSubtle, () -> {
                        String curType = selRec[0] != null ? selRec[0].type : "none";
                        List<DropdownEntry> entries = Arrays.asList(
                            new DropdownEntry("none", "Não repetir", "x", 0, "none".equals(curType)),
                            new DropdownEntry("daily", "Diária", "repeat", pal.monoGreen, "daily".equals(curType)),
                            new DropdownEntry("weekdays", "Dias úteis", "repeat", pal.monoGreen, "weekdays".equals(curType)),
                            new DropdownEntry("weekends", "Fins de semana", "repeat", pal.monoGreen, "weekends".equals(curType)),
                            new DropdownEntry("weekly", "Semanal", "repeat", pal.monoGreen, "weekly".equals(curType)),
                            new DropdownEntry("monthly", "Mensal", "repeat", pal.monoGreen, "monthly".equals(curType)),
                            new DropdownEntry("yearly", "Anual", "repeat", pal.monoGreen, "yearly".equals(curType)),
                            new DropdownEntry("custom_weekdays", "Dias específicos", "calendarGrid", pal.monoCyan, "custom_weekdays".equals(curType))
                        );
                        ExpressiveDropdown.show(recDropAnchor, pal, entries, picked -> {
                            if ("none".equals(picked)) {
                                selRec[0] = null;
                            } else {
                                RecurrenceSpec prev = selRec[0];
                                RecurrenceSpec nr = new RecurrenceSpec();
                                nr.type = picked;
                                if (prev != null) {
                                    nr.excludeHolidays = prev.excludeHolidays;
                                    if (prev.excludedWeekdays != null) nr.excludedWeekdays = new ArrayList<>(prev.excludedWeekdays);
                                    if (prev.excludedDates != null) nr.excludedDates = new ArrayList<>(prev.excludedDates);
                                }
                                if ("custom_weekdays".equals(picked)) {
                                    int dow = DateUtils.getDow(selDate[0] != null ? selDate[0] : DateUtils.todayStr());
                                    nr.days = new ArrayList<>(Collections.singletonList(dow));
                                }
                                selRec[0] = nr;
                                if (selDate[0] == null) selDate[0] = DateUtils.todayStr();
                            }
                            refreshSubControls[0].run();
                        });
                    });
                recDropAnchor.addView(rBtn);

                customDaysRow.removeAllViews();
                if (selRec[0] != null && "custom_weekdays".equals(selRec[0].type)) {
                    customDaysRow.setVisibility(View.VISIBLE);
                    List<Integer> activeDays = selRec[0].days != null ? selRec[0].days : new ArrayList<>();
                    for (int dIdx = 0; dIdx < 7; dIdx++) {
                        final int dayVal = dIdx;
                        boolean on = activeDays.contains(dayVal);
                        TextView pill = new TextView(ctx);
                        pill.setText(DateUtils.WEEKDAY_NAMES_SHORT[dIdx].substring(0, 1));
                        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                        pill.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                        pill.setGravity(Gravity.CENTER);
                        pill.setTextColor(on ? pal.monoCyan : pal.textMuted);
                        pill.setBackground(UiHelper.makeRipple(on ? pal.monoCyanSoft : pal.bgInput,
                            on ? pal.monoCyanBorder : pal.borderSubtle, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 16), pal));
                        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(UiHelper.dp(ctx, 34), UiHelper.dp(ctx, 34));
                        plp.setMargins(UiHelper.dp(ctx, 3), 0, UiHelper.dp(ctx, 3), 0);
                        pill.setOnClickListener(v -> {
                            UiHelper.animatePress(v);
                            if (selRec[0].days == null) selRec[0].days = new ArrayList<>();
                            if (selRec[0].days.contains(dayVal)) {
                                if (selRec[0].days.size() > 1) selRec[0].days.remove(Integer.valueOf(dayVal));
                            } else {
                                selRec[0].days.add(dayVal);
                                Collections.sort(selRec[0].days);
                            }
                            refreshSubControls[0].run();
                        });
                        customDaysRow.addView(pill, plp);
                    }
                } else {
                    customDaysRow.setVisibility(View.GONE);
                }

                exceptionsWrap.removeAllViews();
                if (selRec[0] != null) {
                    exceptionsWrap.setVisibility(View.VISIBLE);
                    TextView exLbl = new TextView(ctx);
                    exLbl.setText("EXCEÇÕES");
                    exLbl.setTextColor(pal.textMuted);
                    exLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
                    exLbl.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                    LinearLayout.LayoutParams ellp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    ellp.bottomMargin = UiHelper.dp(ctx, 6);
                    exceptionsWrap.addView(exLbl, ellp);

                    FlowLayout exFlow = new FlowLayout(ctx, 6, 6);
                    boolean holOn = selRec[0].excludeHolidays;
                    LinearLayout holChip = UiHelper.makeChipButton(ctx, pal, holOn ? "check" : "sparkles", "Pular feriados nacionais",
                        holOn ? pal.monoOrangeSoft : pal.bgInput,
                        holOn ? pal.monoOrange : pal.textSecondary,
                        holOn ? pal.monoOrangeBorder : pal.borderSubtle, () -> {
                            selRec[0].excludeHolidays = !selRec[0].excludeHolidays;
                            refreshSubControls[0].run();
                        });
                    exFlow.addView(holChip);

                    String pickRef = selDate[0];
                    if (pickRef != null) {
                        boolean alreadyEx = selRec[0].excludedDates != null && selRec[0].excludedDates.contains(pickRef);
                        if (!alreadyEx) {
                            LinearLayout addExBtn = UiHelper.makeChipButton(ctx, pal, "plus", "Exceto " + DateUtils.formatShortDate(pickRef),
                                pal.bgInput, pal.textSecondary, pal.borderSubtle, () -> {
                                    if (selRec[0].excludedDates == null) selRec[0].excludedDates = new ArrayList<>();
                                    if (!selRec[0].excludedDates.contains(pickRef)) selRec[0].excludedDates.add(pickRef);
                                    Collections.sort(selRec[0].excludedDates);
                                    refreshSubControls[0].run();
                                });
                            exFlow.addView(addExBtn);
                        }
                    }

                    if (selRec[0].excludedWeekdays != null) {
                        for (Integer wd : new ArrayList<>(selRec[0].excludedWeekdays)) {
                            final int wdVal = wd;
                            LinearLayout wChip = UiHelper.makeChipButton(ctx, pal, "x", "Exc. " + DateUtils.WEEKDAY_NAMES_SHORT[wdVal],
                                pal.monoOrangeSoft, pal.monoOrange, pal.monoOrangeBorder, () -> {
                                    if (selRec[0].excludedWeekdays != null) {
                                        selRec[0].excludedWeekdays.remove(Integer.valueOf(wdVal));
                                        if (selRec[0].excludedWeekdays.isEmpty()) selRec[0].excludedWeekdays = null;
                                    }
                                    refreshSubControls[0].run();
                                });
                            exFlow.addView(wChip);
                        }
                    }

                    if (selRec[0].excludedDates != null) {
                        for (String ds : new ArrayList<>(selRec[0].excludedDates)) {
                            final String dsVal = ds;
                            LinearLayout dChip = UiHelper.makeChipButton(ctx, pal, "x", "Exc. " + DateUtils.formatShortDate(dsVal),
                                pal.monoOrangeSoft, pal.monoOrange, pal.monoOrangeBorder, () -> {
                                    if (selRec[0].excludedDates != null) {
                                        selRec[0].excludedDates.remove(dsVal);
                                        if (selRec[0].excludedDates.isEmpty()) selRec[0].excludedDates = null;
                                    }
                                    refreshSubControls[0].run();
                                });
                            exFlow.addView(dChip);
                        }
                    }
                    exceptionsWrap.addView(exFlow);
                } else {
                    exceptionsWrap.setVisibility(View.GONE);
                }
            };
            refreshSubControls[0].run();

            LinearLayout footer = new LinearLayout(ctx);
            footer.setGravity(Gravity.END);
            LinearLayout saveBtn = UiHelper.makeChipButton(ctx, pal, "check", "Confirmar",
                pal.accentBtnBg, pal.accentBtnFg, Color.TRANSPARENT, () -> {
                    holder[0].dismiss();
                    cb.onSave(selDate[0], selTime[0], selRec[0]);
                });
            saveBtn.setPadding(UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 10));
            footer.addView(saveBtn);
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.topMargin = UiHelper.dp(ctx, 16);
            body.addView(footer, flp);

            holder[0] = createExpressiveDialog(ctx, pal, "Agendamento", body, true);
            showSafely(ctx, holder[0]);
        }

        static void showConfirmDialog(Context ctx, ThemePalette pal, String title, String message,
                                      String confirmLabel, boolean danger, Runnable onConfirm) {
            LinearLayout body = new LinearLayout(ctx);
            body.setOrientation(LinearLayout.VERTICAL);
            final Dialog[] holder = new Dialog[1];

            TextView msg = new TextView(ctx);
            msg.setText(message);
            msg.setTextColor(pal.textSecondary);
            msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            msg.setLineSpacing(UiHelper.dp(ctx, 3), 1f);
            body.addView(msg);

            LinearLayout btns = new LinearLayout(ctx);
            btns.setGravity(Gravity.END);
            LinearLayout cancelBtn = UiHelper.makeChipButton(ctx, pal, null, "Cancelar",
                pal.bgInput, pal.textSecondary, pal.borderSubtle, () -> holder[0].dismiss());
            cancelBtn.setPadding(UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 10));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.setMarginEnd(UiHelper.dp(ctx, 8));
            btns.addView(cancelBtn, clp);

            LinearLayout okBtn = UiHelper.makeChipButton(ctx, pal, null, confirmLabel,
                danger ? pal.monoRedSoft : pal.accentBtnBg,
                danger ? pal.monoRed : pal.accentBtnFg,
                danger ? pal.monoRedBorder : Color.TRANSPARENT, () -> {
                    holder[0].dismiss();
                    onConfirm.run();
                });
            okBtn.setPadding(UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 10));
            btns.addView(okBtn);

            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.topMargin = UiHelper.dp(ctx, 18);
            body.addView(btns, blp);

            holder[0] = createExpressiveDialog(ctx, pal, title, body, false);
            showSafely(ctx, holder[0]);
        }

        static void showIncompleteStepsConfirmDialog(Context ctx, ThemePalette pal, int pendingCount, Runnable onConfirm) {
            LinearLayout body = new LinearLayout(ctx);
            body.setOrientation(LinearLayout.VERTICAL);
            final Dialog[] holder = new Dialog[1];

            LinearLayout badgeRow = new LinearLayout(ctx);
            badgeRow.setOrientation(LinearLayout.HORIZONTAL);
            badgeRow.setGravity(Gravity.CENTER_VERTICAL);
            badgeRow.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10));
            badgeRow.setBackground(UiHelper.makeBox(pal.monoYellowSoft, pal.monoYellowBorder, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14)));

            VectorIconView ic = new VectorIconView(ctx, "listChecks", pal.monoYellow);
            LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 18));
            icLp.setMarginEnd(UiHelper.dp(ctx, 10));
            badgeRow.addView(ic, icLp);

            TextView countTv = new TextView(ctx);
            countTv.setText(pendingCount == 1
                ? "1 passo ainda não concluído"
                : pendingCount + " passos ainda não concluídos");
            countTv.setTextColor(pal.monoYellow);
            countTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            countTv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            badgeRow.addView(countTv);

            LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            brlp.bottomMargin = UiHelper.dp(ctx, 12);
            body.addView(badgeRow, brlp);

            TextView msg = new TextView(ctx);
            msg.setText(pendingCount == 1
                ? "Ao marcar esta tarefa como concluída, o passo restante também será marcado como concluído."
                : "Ao marcar esta tarefa como concluída, os " + pendingCount + " passos restantes também serão marcados como concluídos.");
            msg.setTextColor(pal.textSecondary);
            msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            msg.setLineSpacing(UiHelper.dp(ctx, 3), 1f);
            body.addView(msg);

            LinearLayout btns = new LinearLayout(ctx);
            btns.setOrientation(LinearLayout.VERTICAL);

            LinearLayout okBtn = UiHelper.makeChipButton(ctx, pal, "check", "Marcar como concluído",
                pal.accentBtnBg, pal.accentBtnFg, Color.TRANSPARENT, () -> {
                    holder[0].dismiss();
                    if (onConfirm != null) onConfirm.run();
                });
            okBtn.setPadding(UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 11));
            LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            olp.bottomMargin = UiHelper.dp(ctx, 8);
            btns.addView(okBtn, olp);

            LinearLayout cancelBtn = UiHelper.makeChipButton(ctx, pal, null, "Cancelar",
                pal.bgInput, pal.textSecondary, pal.borderSubtle, () -> holder[0].dismiss());
            cancelBtn.setPadding(UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 16), UiHelper.dp(ctx, 11));
            btns.addView(cancelBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.topMargin = UiHelper.dp(ctx, 16);
            body.addView(btns, blp);

            holder[0] = createExpressiveDialog(ctx, pal, "Concluir tarefa?", body, true);
            showSafely(ctx, holder[0]);
        }

        interface ConflictDialogHandler {
            void onKeepDraft();
            void onCreateAnyway();
            void onOpenConflictTask(String taskId);
        }

        static void showConflictDialog(Context ctx, ThemePalette pal, TaskItem draftTask, List<ConflictMatch> matches, ConflictDialogHandler handler) {
            LinearLayout body = new LinearLayout(ctx);
            body.setOrientation(LinearLayout.VERTICAL);
            final Dialog[] holder = new Dialog[1];

            TextView intro = new TextView(ctx);
            intro.setText("Encontramos conflito com tarefas existentes. Salvamos em Rascunhos por segurança:");
            intro.setTextColor(pal.textSecondary);
            intro.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ilp.bottomMargin = UiHelper.dp(ctx, 12);
            body.addView(intro, ilp);

            for (ConflictMatch cm : matches) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10));
                row.setBackground(UiHelper.makeRipple(pal.monoOrangeSoft, pal.monoOrangeBorder, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14), pal));

                TextView t1 = new TextView(ctx);
                t1.setText(DateUtils.formatDynamicTitle(cm.task, Calendar.getInstance()));
                t1.setTextColor(pal.textPrimary);
                t1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                t1.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                row.addView(t1);

                TextView t2 = new TextView(ctx);
                t2.setText(cm.detail);
                t2.setTextColor(pal.monoOrange);
                t2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                row.addView(t2);

                row.setOnClickListener(v -> {
                    holder[0].dismiss();
                    handler.onOpenConflictTask(cm.task.id);
                });
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = UiHelper.dp(ctx, 8);
                body.addView(row, rlp);
            }

            LinearLayout btns = new LinearLayout(ctx);
            btns.setOrientation(LinearLayout.VERTICAL);

            LinearLayout forceBtn = UiHelper.makeChipButton(ctx, pal, "check", "Criar mesmo assim",
                pal.accentBtnBg, pal.accentBtnFg, Color.TRANSPARENT, () -> {
                    holder[0].dismiss();
                    handler.onCreateAnyway();
                });
            forceBtn.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 11));
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.bottomMargin = UiHelper.dp(ctx, 8);
            btns.addView(forceBtn, flp);

            LinearLayout keepBtn = UiHelper.makeChipButton(ctx, pal, null, "Manter em Rascunhos",
                pal.bgInput, pal.textSecondary, pal.borderSubtle, () -> {
                    holder[0].dismiss();
                    handler.onKeepDraft();
                });
            keepBtn.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 11), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 11));
            btns.addView(keepBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.topMargin = UiHelper.dp(ctx, 8);
            body.addView(btns, blp);

            holder[0] = createExpressiveDialog(ctx, pal, "Possível conflito", body, true);
            showSafely(ctx, holder[0]);
        }

        interface DataTransferActions {
            void onExportFile();
            void onCopyJson();
            void onImportFile(String mode);
            void onImportText(String json, String mode);
        }

        static void showDataTransferDialog(Context ctx, ThemePalette pal, DataTransferActions actions) {
            LinearLayout body = new LinearLayout(ctx);
            body.setOrientation(LinearLayout.VERTICAL);
            final Dialog[] holder = new Dialog[1];

            TextView expLbl = new TextView(ctx);
            expLbl.setText("EXPORTAR (JSON v3)");
            expLbl.setTextColor(pal.textMuted);
            expLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            expLbl.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            body.addView(expLbl);

            LinearLayout expRow = new LinearLayout(ctx);
            expRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams erlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            erlp.topMargin = UiHelper.dp(ctx, 8);
            erlp.bottomMargin = UiHelper.dp(ctx, 16);

            LinearLayout saveFileBtn = UiHelper.makeChipButton(ctx, pal, "download", "Salvar .json",
                pal.accentBtnBg, pal.accentBtnFg, Color.TRANSPARENT, () -> {
                    holder[0].dismiss();
                    actions.onExportFile();
                });
            saveFileBtn.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10));
            LinearLayout.LayoutParams sflp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sflp.setMarginEnd(UiHelper.dp(ctx, 8));
            expRow.addView(saveFileBtn, sflp);

            LinearLayout copyBtn = UiHelper.makeChipButton(ctx, pal, "copy", "Copiar JSON",
                pal.bgInput, pal.textPrimary, pal.borderSubtle, () -> {
                    holder[0].dismiss();
                    actions.onCopyJson();
                });
            copyBtn.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10));
            expRow.addView(copyBtn);
            body.addView(expRow, erlp);

            TextView impLbl = new TextView(ctx);
            impLbl.setText("IMPORTAR ARQUIVO OU COLAR JSON");
            impLbl.setTextColor(pal.textMuted);
            impLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            impLbl.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            body.addView(impLbl);

            final String[] importMode = {"merge"};
            LinearLayout modeRow = new LinearLayout(ctx);
            modeRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams mrlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mrlp.topMargin = UiHelper.dp(ctx, 8);
            mrlp.bottomMargin = UiHelper.dp(ctx, 10);

            LinearLayout mergeChip = new LinearLayout(ctx);
            LinearLayout replaceChip = new LinearLayout(ctx);
            Runnable refreshMode = () -> {
                boolean isMerge = "merge".equals(importMode[0]);
                mergeChip.setBackground(UiHelper.makeRipple(isMerge ? pal.monoGreenSoft : pal.bgInput,
                    isMerge ? pal.monoGreenBorder : pal.borderSubtle, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 999), pal));
                ((TextView) mergeChip.getChildAt(0)).setTextColor(isMerge ? pal.monoGreen : pal.textSecondary);
                replaceChip.setBackground(UiHelper.makeRipple(!isMerge ? pal.monoOrangeSoft : pal.bgInput,
                    !isMerge ? pal.monoOrangeBorder : pal.borderSubtle, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 999), pal));
                ((TextView) replaceChip.getChildAt(0)).setTextColor(!isMerge ? pal.monoOrange : pal.textSecondary);
            };

            mergeChip.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 8));
            TextView mTv = new TextView(ctx);
            mTv.setText("Mesclar");
            mTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            mTv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            mergeChip.addView(mTv);
            mergeChip.setOnClickListener(v -> { importMode[0] = "merge"; refreshMode.run(); });

            replaceChip.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 8), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 8));
            TextView rTv = new TextView(ctx);
            rTv.setText("Substituir tudo");
            rTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            rTv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            replaceChip.addView(rTv);
            replaceChip.setOnClickListener(v -> { importMode[0] = "replace"; refreshMode.run(); });
            refreshMode.run();

            LinearLayout.LayoutParams mcLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mcLp.setMarginEnd(UiHelper.dp(ctx, 8));
            modeRow.addView(mergeChip, mcLp);
            modeRow.addView(replaceChip);
            body.addView(modeRow, mrlp);

            LinearLayout pickFileBtn = UiHelper.makeChipButton(ctx, pal, "upload", "Escolher arquivo .json",
                pal.monoCyanSoft, pal.monoCyan, pal.monoCyanBorder, () -> {
                    holder[0].dismiss();
                    actions.onImportFile(importMode[0]);
                });
            pickFileBtn.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10));
            LinearLayout.LayoutParams pflp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pflp.bottomMargin = UiHelper.dp(ctx, 10);
            body.addView(pickFileBtn, pflp);

            EditText pasteInput = new EditText(ctx);
            pasteInput.setHint("Ou cole o conteúdo JSON aqui...");
            pasteInput.setHintTextColor(pal.textDim);
            pasteInput.setTextColor(pal.textPrimary);
            pasteInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            pasteInput.setTypeface(Typeface.MONOSPACE);
            pasteInput.setMinLines(3);
            pasteInput.setMaxLines(6);
            pasteInput.setGravity(Gravity.TOP | Gravity.START);
            pasteInput.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10));
            pasteInput.setBackground(UiHelper.makeBox(pal.bgInput, pal.borderSubtle, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14)));
            LinearLayout.LayoutParams pilp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pilp.bottomMargin = UiHelper.dp(ctx, 10);
            body.addView(pasteInput, pilp);

            LinearLayout pasteImportBtn = UiHelper.makeChipButton(ctx, pal, "check", "Importar texto colado",
                pal.bgSurfaceActive, pal.textPrimary, pal.borderDefault, () -> {
                    String txt = pasteInput.getText().toString().trim();
                    holder[0].dismiss();
                    actions.onImportText(txt, importMode[0]);
                });
            pasteImportBtn.setPadding(UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 14), UiHelper.dp(ctx, 10));
            body.addView(pasteImportBtn);

            holder[0] = createExpressiveDialog(ctx, pal, "Exportar & Importar Dados", body, true);
            showSafely(ctx, holder[0]);
        }

        static void showWelcomeDialog(Context ctx, ThemePalette pal, Runnable onDone) {
            LinearLayout body = new LinearLayout(ctx);
            body.setOrientation(LinearLayout.VERTICAL);
            final Dialog[] holder = new Dialog[1];

            String[][] tips = {
                {"Agendamento natural", "Digite \"Reunião amanhã às 14h\", \"Ir à praia no reveillon\" ou \"toda seg, qua e sex, menos nos feriados\".", String.valueOf(pal.monoYellow)},
                {"Feriados e exceções", "Feriados nacionais do Brasil ganham destaque roxo no calendário e podem ser ignorados em recorrências.", String.valueOf(pal.monoPurple)},
                {"Prefixos rápidos", "Use ! no início para rascunho, #tag para organizar e :1 / :2 / :3 para prioridade.", String.valueOf(pal.monoCyan)},
                {"Etapas e gestos", "Escreva \"1. Comprar pão, 2. Passar café\" e deslize cards para concluir ou enviar à lixeira.", String.valueOf(pal.monoGreen)},
                {"Backup automático + JSON", "Seus dados sincronizam via Android Backup e podem ser exportados em JSON v3.", String.valueOf(pal.monoOrange)}
            };

            for (String[] tip : tips) {
                LinearLayout card = new LinearLayout(ctx);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 10));
                card.setBackground(UiHelper.makeBox(pal.bgInput, pal.borderSubtle, UiHelper.dp(ctx, 1), UiHelper.dp(ctx, 14)));

                TextView t1 = new TextView(ctx);
                t1.setText(tip[0]);
                t1.setTextColor(Integer.parseInt(tip[2]));
                t1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                t1.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                card.addView(t1);

                TextView t2 = new TextView(ctx);
                t2.setText(tip[1]);
                t2.setTextColor(pal.textSecondary);
                t2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                t2.setLineSpacing(UiHelper.dp(ctx, 2), 1f);
                card.addView(t2);

                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                clp.bottomMargin = UiHelper.dp(ctx, 8);
                body.addView(card, clp);
            }

            LinearLayout goBtn = UiHelper.makeChipButton(ctx, pal, "check", "Começar a usar",
                pal.accentBtnBg, pal.accentBtnFg, Color.TRANSPARENT, () -> {
                    holder[0].dismiss();
                    if (onDone != null) onDone.run();
                });
            goBtn.setGravity(Gravity.CENTER);
            goBtn.setPadding(UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 12), UiHelper.dp(ctx, 18), UiHelper.dp(ctx, 12));
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            glp.topMargin = UiHelper.dp(ctx, 6);
            body.addView(goBtn, glp);

            holder[0] = createExpressiveDialog(ctx, pal, "Bem-vindo ao Tarefas", body, true);
            showSafely(ctx, holder[0]);
        }
    }

    public static final class MainActivity extends Activity {
        private static final int REQ_EXPORT_JSON = 4101;
        private static final int REQ_IMPORT_JSON = 4102;
        private static final int REQ_POST_NOTIF = 4103;

        private TaskStore store;
        private ThemePalette pal;
        private final Handler mainHandler = new Handler(Looper.getMainLooper());
        private static final class TitleBinding {
            final TextView view;
            final TaskItem task;
            TitleBinding(TextView view, TaskItem task) {
                this.view = view;
                this.task = task;
            }
        }
        private final List<TitleBinding> titleBindings = new ArrayList<>();
        private final Runnable dynamicTitleTicker = new Runnable() {
            @Override
            public void run() {
                Calendar now = Calendar.getInstance();
                for (int i = titleBindings.size() - 1; i >= 0; i--) {
                    TitleBinding tb = titleBindings.get(i);
                    if (!tb.view.isAttachedToWindow()) continue;
                    String next = DateUtils.formatDynamicTitle(tb.task, now);
                    if (!next.contentEquals(tb.view.getText())) {
                        tb.view.setText(next);
                    }
                }
                mainHandler.postDelayed(this, 30_000L);
            }
        };

        // Navigation & UI state
        private String activeCategory = "today";
        private String tagFilterId = null;
        private String selectedTaskId = null;
        private boolean searchOpen = false;
        private String searchQuery = "";
        private boolean drawerOpen = false;
        private boolean notifBannerDismissed = false;
        private String pendingImportMode = "merge";

        // Calendar view state
        private int calYear;
        private int calMonth0;
        private String calSelectedDate;

        // Composer state
        private String manualPriority = null;
        private String manualDueDate = null;
        private String manualDueTime = null;
        private RecurrenceSpec manualRecurrence = null;
        private boolean manualDraft = false;
        private final List<String> manualTagIds = new ArrayList<>();
        private final List<StepItem> manualSteps = new ArrayList<>();
        private final NlpOptions nlpOpts = new NlpOptions();
        private NlpParseResult lastNlp = new NlpParseResult();
        private boolean updatingComposerSpans = false;

        // Insets
        private int insetTop = 0;
        private int insetBottom = 0;
        private int insetLeft = 0;
        private int insetRight = 0;
        private int insetImeBottom = 0;

        // Root views
        private FrameLayout rootContainer;
        private LinearLayout shellRow;
        private LinearLayout tabletSidebar;
        private View sidebarDivider;
        private LinearLayout mainColumn;
        private LinearLayout mobileHeader;
        private FrameLayout mobileLeftBtnSlot;
        private LinearLayout wideHeader;
        private FrameLayout wideBackBtn;
        private TextView wideHeaderTitle;
        private TextView wideHeaderSubtitle;
        private View headerDivider;
        private TextView headerTitleView;
        private TextView headerSubtitleView;
        private FrameLayout contentHost;
        private LinearLayout composerDock;
        private HorizontalScrollView composerChipScroll;
        private EditText composerInput;
        private LinearLayout composerChipsRow;
        private LinearLayout composerToolsRow;
        private FrameLayout composerSendBtn;

        // Overlays
        private FrameLayout drawerScrim;
        private LinearLayout drawerPanel;
        private FrameLayout searchOverlay;
        private EditText searchInput;
        private LinearLayout searchResultsList;
        private FrameLayout detailOverlay;
        private LinearLayout toastHost;
        private Runnable toastHideTask;

        // Predictive back (API 33+)
        private Object predictiveBackCallback = null;
        private boolean predictiveBackRegistered = false;

        // Active task detail backing reference
        private TaskItem detailDraftModel = null;

        private Boolean lastBuiltLightMode = null;
        private String lastBuiltPaletteId = null;

        private static final class Api30Helper {
            static void setDecorFitsSystemWindows(Window win, boolean fit) {
                win.setDecorFitsSystemWindows(fit);
            }

            static void setSystemBarsAppearance(Window win, boolean isLight) {
                WindowInsetsController wic = win.getInsetsController();
                if (wic != null) {
                    int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    wic.setSystemBarsAppearance(isLight ? mask : 0, mask);
                }
            }

            static void readInsets(WindowInsets insets, int[] out) {
                android.graphics.Insets sys = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                android.graphics.Insets ime = insets.getInsets(WindowInsets.Type.ime());
                out[0] = sys.top;
                out[1] = sys.bottom;
                out[2] = sys.left;
                out[3] = sys.right;
                out[4] = ime.bottom;
            }
        }

        private static final class Api33BackHelper {
            static Object createCallback(Runnable handler) {
                return (android.window.OnBackInvokedCallback) handler::run;
            }

            static void register(Activity act, Object cbObj) {
                if (cbObj instanceof android.window.OnBackInvokedCallback) {
                    act.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                        android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                        (android.window.OnBackInvokedCallback) cbObj);
                }
            }

            static void unregister(Activity act, Object cbObj) {
                if (cbObj instanceof android.window.OnBackInvokedCallback) {
                    act.getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(
                        (android.window.OnBackInvokedCallback) cbObj);
                }
            }
        }

        @Override
        protected void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            store = TaskStore.get(this);
            NotificationScheduler.ensureChannels(this);

            Calendar now = Calendar.getInstance();
            calYear = now.get(Calendar.YEAR);
            calMonth0 = now.get(Calendar.MONTH);
            calSelectedDate = DateUtils.toDateStr(now);

            pal = ThemePalette.resolve(this, store.themeMode, store.themeName);
            initPredictiveBack();
            buildShell();
            setupEdgeToEdge();
            handleLaunchIntent(getIntent());
            renderAll();

            if (!store.welcomeSeen) {
                mainHandler.postDelayed(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        ModalDialogs.showWelcomeDialog(this, pal, () -> store.markWelcomeSeen(this));
                    }
                }, 250);
            }
            NotificationScheduler.rescheduleAll(this);
        }

        private void initPredictiveBack() {
            if (Build.VERSION.SDK_INT >= 33) {
                try {
                    predictiveBackCallback = Api33BackHelper.createCallback(this::handleBackNavigation);
                } catch (Throwable ignored) {}
            }
        }

        private void syncBackCallback() {
            if (Build.VERSION.SDK_INT >= 33 && predictiveBackCallback != null) {
                try {
                    boolean shouldIntercept = drawerOpen || searchOpen || selectedTaskId != null || !"today".equals(activeCategory);
                    if (shouldIntercept && !predictiveBackRegistered) {
                        Api33BackHelper.register(this, predictiveBackCallback);
                        predictiveBackRegistered = true;
                    } else if (!shouldIntercept && predictiveBackRegistered) {
                        Api33BackHelper.unregister(this, predictiveBackCallback);
                        predictiveBackRegistered = false;
                    }
                } catch (Throwable ignored) {}
            }
        }

        @Override
        protected void onNewIntent(Intent intent) {
            super.onNewIntent(intent);
            setIntent(intent);
            handleLaunchIntent(intent);
            renderAll();
        }

        @Override
        protected void onResume() {
            super.onResume();
            store.purgeExpiredTrash(this);
            NotificationScheduler.rescheduleAll(this);
            WidgetHelper.updateAllWidgets(this);
            refreshThemeAndRender();
            mainHandler.removeCallbacks(dynamicTitleTicker);
            mainHandler.postDelayed(dynamicTitleTicker, 30_000L);
        }

        @Override
        protected void onPause() {
            mainHandler.removeCallbacks(dynamicTitleTicker);
            super.onPause();
        }

        @Override
        public void onConfigurationChanged(Configuration newConfig) {
            super.onConfigurationChanged(newConfig);
            WidgetHelper.updateAllWidgets(this);
            refreshThemeAndRender();
        }

        private void handleLaunchIntent(Intent intent) {
            if (intent == null) return;
            String cat = intent.getStringExtra(EXTRA_CATEGORY);
            if ("today".equals(cat) || "scheduled".equals(cat)) {
                if (drawerOpen) toggleDrawer(false);
                if (searchOpen) closeSearch();
                activeCategory = cat;
                tagFilterId = null;
            }
            String taskId = intent.getStringExtra(EXTRA_TASK_ID);
            if (taskId != null && store.getTaskById(taskId) != null) {
                openTaskDetail(taskId);
                return;
            }
            if (intent.getBooleanExtra(EXTRA_FOCUS_COMPOSER, false)) {
                if (selectedTaskId != null || (detailOverlay != null && detailOverlay.getVisibility() == View.VISIBLE)) {
                    closeTaskDetail(true);
                }
                mainHandler.postDelayed(() -> {
                    if (!isFinishing() && !isDestroyed() && composerInput != null) {
                        composerInput.requestFocus();
                        showKeyboard(composerInput);
                    }
                }, 140);
            }
        }

        @SuppressWarnings("deprecation")
        private void setupEdgeToEdge() {
            Window win = getWindow();
            if (win == null) return;
            if (Build.VERSION.SDK_INT >= 30) {
                Api30Helper.setDecorFitsSystemWindows(win, false);
            } else {
                win.getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
            }
            win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            applySystemBarAppearance();
        }

        @SuppressWarnings("deprecation")
        private void applySystemBarAppearance() {
            Window win = getWindow();
            if (win == null) return;
            win.setStatusBarColor(Color.TRANSPARENT);
            win.setNavigationBarColor(Color.TRANSPARENT);
            if (Build.VERSION.SDK_INT >= 30) {
                Api30Helper.setSystemBarsAppearance(win, pal.isLight);
            } else {
                View decor = win.getDecorView();
                int flags = decor.getSystemUiVisibility();
                if (pal.isLight) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                } else {
                    flags &= ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
                }
                decor.setSystemUiVisibility(flags);
            }
        }

        private boolean isWideLayout() {
            return getResources().getConfiguration().screenWidthDp >= 720;
        }

        private void refreshThemeAndRender() {
            ThemePalette nextPal = ThemePalette.resolve(this, store.themeMode, store.themeName);
            boolean needRebuild = lastBuiltLightMode == null || lastBuiltLightMode != nextPal.isLight || !nextPal.id.equals(lastBuiltPaletteId) || rootContainer == null;
            pal = nextPal;
            applySystemBarAppearance();
            if (needRebuild) {
                buildShell();
            }
            renderAll();
        }

        @SuppressWarnings("deprecation")
        private void buildShell() {
            if (rootContainer == null) {
                rootContainer = new FrameLayout(this);
                setContentView(rootContainer);
                rootContainer.setOnApplyWindowInsetsListener((v, insets) -> {
                    if (Build.VERSION.SDK_INT >= 30) {
                        int[] vals = new int[5];
                        Api30Helper.readInsets(insets, vals);
                        insetTop = vals[0];
                        insetBottom = vals[1];
                        insetLeft = vals[2];
                        insetRight = vals[3];
                        insetImeBottom = vals[4];
                    } else {
                        insetTop = insets.getSystemWindowInsetTop();
                        insetBottom = insets.getSystemWindowInsetBottom();
                        insetLeft = insets.getSystemWindowInsetLeft();
                        insetRight = insets.getSystemWindowInsetRight();
                        insetImeBottom = 0;
                    }
                    applyInsetsToLayout();
                    return insets;
                });
            }

            lastBuiltLightMode = pal.isLight;
            lastBuiltPaletteId = pal.id;
            String preservedDraftText = composerInput != null ? composerInput.getText().toString() : "";
            rootContainer.removeAllViews();
            rootContainer.setBackgroundColor(pal.bgCanvas);

            shellRow = new LinearLayout(this);
            shellRow.setOrientation(LinearLayout.HORIZONTAL);
            rootContainer.addView(shellRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            // Persistent Sidebar for Wide/Tablet screens
            tabletSidebar = new LinearLayout(this);
            tabletSidebar.setOrientation(LinearLayout.VERTICAL);
            tabletSidebar.setBackgroundColor(pal.bgSidebar);
            shellRow.addView(tabletSidebar, new LinearLayout.LayoutParams(
                UiHelper.dp(this, 268), ViewGroup.LayoutParams.MATCH_PARENT));

            sidebarDivider = new View(this);
            sidebarDivider.setBackgroundColor(pal.borderSubtle);
            shellRow.addView(sidebarDivider, new LinearLayout.LayoutParams(
                UiHelper.dp(this, 1), ViewGroup.LayoutParams.MATCH_PARENT));

            // Main pane wrapper (holds mainColumn + pane overlays so tabletSidebar stays visible on >= 720dp)
            FrameLayout mainPane = new FrameLayout(this);
            shellRow.addView(mainPane, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

            // Main column
            mainColumn = new LinearLayout(this);
            mainColumn.setOrientation(LinearLayout.VERTICAL);
            mainColumn.setBackgroundColor(pal.bgCanvas);
            mainPane.addView(mainColumn, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            // Mobile Header (Search left, Title center, Hamburger Menu right)
            mobileHeader = new LinearLayout(this);
            mobileHeader.setOrientation(LinearLayout.HORIZONTAL);
            mobileHeader.setGravity(Gravity.CENTER_VERTICAL);
            mobileHeader.setBackgroundColor(pal.bgChrome);
            mobileHeader.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 8), UiHelper.dp(this, 10), UiHelper.dp(this, 8));

            mobileLeftBtnSlot = new FrameLayout(this);
            mobileHeader.addView(mobileLeftBtnSlot, new LinearLayout.LayoutParams(UiHelper.dp(this, 40), UiHelper.dp(this, 40)));

            LinearLayout titleCol = new LinearLayout(this);
            titleCol.setOrientation(LinearLayout.VERTICAL);
            titleCol.setGravity(Gravity.CENTER);
            headerTitleView = new TextView(this);
            headerTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
            headerTitleView.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            headerTitleView.setTextColor(pal.textPrimary);
            headerTitleView.setGravity(Gravity.CENTER);
            titleCol.addView(headerTitleView);

            headerSubtitleView = new TextView(this);
            headerSubtitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            headerSubtitleView.setTextColor(pal.textMuted);
            headerSubtitleView.setGravity(Gravity.CENTER);
            titleCol.addView(headerSubtitleView);
            mobileHeader.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            FrameLayout menuBtn = makeHeaderIconBtn("menu", () -> toggleDrawer(true));
            mobileHeader.addView(menuBtn, new LinearLayout.LayoutParams(UiHelper.dp(this, 40), UiHelper.dp(this, 40)));

            mainColumn.addView(mobileHeader, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            // Wide/Tablet Header (Left-aligned view title + subtitle)
            wideHeader = new LinearLayout(this);
            wideHeader.setOrientation(LinearLayout.HORIZONTAL);
            wideHeader.setGravity(Gravity.CENTER_VERTICAL);
            wideHeader.setBackgroundColor(pal.bgCanvas);
            wideHeader.setPadding(UiHelper.dp(this, 22), UiHelper.dp(this, 14), UiHelper.dp(this, 22), UiHelper.dp(this, 10));

            wideBackBtn = makeHeaderIconBtn("arrowLeft", () -> {
                activeCategory = "settings";
                renderAll();
            });
            wideBackBtn.setVisibility(View.GONE);
            LinearLayout.LayoutParams wblp = new LinearLayout.LayoutParams(UiHelper.dp(this, 40), UiHelper.dp(this, 40));
            wblp.setMarginEnd(UiHelper.dp(this, 10));
            wideHeader.addView(wideBackBtn, wblp);

            LinearLayout wideTitleCol = new LinearLayout(this);
            wideTitleCol.setOrientation(LinearLayout.VERTICAL);
            wideHeaderTitle = new TextView(this);
            wideHeaderTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
            wideHeaderTitle.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            wideHeaderTitle.setTextColor(pal.textPrimary);
            wideTitleCol.addView(wideHeaderTitle);

            wideHeaderSubtitle = new TextView(this);
            wideHeaderSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            wideHeaderSubtitle.setTextColor(pal.textMuted);
            wideTitleCol.addView(wideHeaderSubtitle);
            wideHeader.addView(wideTitleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            mainColumn.addView(wideHeader, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            headerDivider = new View(this);
            headerDivider.setBackgroundColor(pal.borderSubtle);
            mainColumn.addView(headerDivider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 1)));

            // Content host
            contentHost = new FrameLayout(this);
            mainColumn.addView(contentHost, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            // Bottom Prompt Composer Dock
            buildComposerDock(preservedDraftText);
            mainColumn.addView(composerDock, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            // Hamburger Drawer Overlay
            buildDrawerOverlay();
            rootContainer.addView(drawerScrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            // Search Overlay (inside mainPane so wide sidebar remains visible)
            buildSearchOverlay();
            mainPane.addView(searchOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            // Task Detail Overlay (inside mainPane so wide sidebar remains visible)
            detailOverlay = new FrameLayout(this);
            detailOverlay.setVisibility(View.GONE);
            detailOverlay.setBackgroundColor(pal.bgCanvas);
            detailOverlay.setClickable(true);
            mainPane.addView(detailOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            // Floating Toast Host
            toastHost = new LinearLayout(this);
            toastHost.setOrientation(LinearLayout.HORIZONTAL);
            toastHost.setGravity(Gravity.CENTER);
            toastHost.setVisibility(View.GONE);
            FrameLayout.LayoutParams thlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
            rootContainer.addView(toastHost, thlp);

            applyInsetsToLayout();
        }

        private FrameLayout makeHeaderIconBtn(String icon, Runnable onClick) {
            return UiHelper.makeIconButton(this, pal, icon, pal.textPrimary,
                Color.TRANSPARENT, Color.TRANSPARENT, 21, 999f, onClick);
        }

        private void applyInsetsToLayout() {
            int bottomSafe = Math.max(insetBottom, insetImeBottom);
            boolean wide = isWideLayout();
            boolean composerVisible = composerDock != null && composerDock.getVisibility() == View.VISIBLE;

            if (tabletSidebar != null) {
                tabletSidebar.setVisibility(wide ? View.VISIBLE : View.GONE);
                tabletSidebar.setPadding(insetLeft + UiHelper.dp(this, 14), insetTop + UiHelper.dp(this, 16),
                    UiHelper.dp(this, 14), insetBottom + UiHelper.dp(this, 16));
            }
            if (sidebarDivider != null) {
                sidebarDivider.setVisibility(wide ? View.VISIBLE : View.GONE);
            }
            if (mobileHeader != null) {
                mobileHeader.setVisibility(wide ? View.GONE : View.VISIBLE);
                mobileHeader.setPadding(
                    (wide ? 0 : insetLeft) + UiHelper.dp(this, 10),
                    insetTop + UiHelper.dp(this, 8),
                    insetRight + UiHelper.dp(this, 10),
                    UiHelper.dp(this, 8));
            }
            if (wideHeader != null) {
                wideHeader.setVisibility(wide ? View.VISIBLE : View.GONE);
                wideHeader.setPadding(
                    UiHelper.dp(this, 22),
                    insetTop + UiHelper.dp(this, 14),
                    insetRight + UiHelper.dp(this, 22),
                    UiHelper.dp(this, 10));
            }
            if (headerDivider != null) {
                headerDivider.setVisibility(View.VISIBLE);
            }
            if (contentHost != null) {
                contentHost.setPadding(wide ? 0 : insetLeft, 0, insetRight, composerVisible ? 0 : bottomSafe);
            }
            if (composerDock != null) {
                composerDock.setPadding(
                    (wide ? 0 : insetLeft) + UiHelper.dp(this, 12),
                    UiHelper.dp(this, 6),
                    insetRight + UiHelper.dp(this, 12),
                    bottomSafe + UiHelper.dp(this, 10));
            }
            if (drawerPanel != null) {
                drawerPanel.setPadding(UiHelper.dp(this, 16), insetTop + UiHelper.dp(this, 16),
                    insetRight + UiHelper.dp(this, 16), insetBottom + UiHelper.dp(this, 18));
            }
            if (searchOverlay != null) {
                searchOverlay.setPadding(wide ? 0 : insetLeft, insetTop, insetRight, bottomSafe);
            }
            if (detailOverlay != null) {
                detailOverlay.setPadding(wide ? 0 : insetLeft, insetTop, insetRight, bottomSafe);
            }
            if (toastHost != null) {
                int dockH = composerVisible && composerDock.getHeight() > 0
                    ? composerDock.getHeight() - bottomSafe + UiHelper.dp(this, 10)
                    : (composerVisible ? UiHelper.dp(this, 118) : UiHelper.dp(this, 18));
                toastHost.setPadding(UiHelper.dp(this, 16), 0, UiHelper.dp(this, 16), bottomSafe + dockH);
            }
        }

        private void buildComposerDock(String initialText) {
            composerDock = new LinearLayout(this);
            composerDock.setOrientation(LinearLayout.VERTICAL);
            composerDock.setGravity(Gravity.CENTER_HORIZONTAL);
            composerDock.setBackgroundColor(pal.bgCanvas);

            // Detected NLP / Manual summary chips
            composerChipScroll = new MaxWidthHorizontalScrollView(this, 680);
            composerChipScroll.setHorizontalScrollBarEnabled(false);
            composerChipScroll.setVisibility(View.GONE);
            composerChipsRow = new LinearLayout(this);
            composerChipsRow.setOrientation(LinearLayout.HORIZONTAL);
            composerChipScroll.addView(composerChipsRow);
            composerDock.addView(composerChipScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            // Floating rounded Monokai Pro composer card
            LinearLayout card = new MaxWidthLinearLayout(this, 680);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 9), UiHelper.dp(this, 10), UiHelper.dp(this, 9));
            card.setBackground(UiHelper.makeBox(pal.bgChrome, pal.borderDefault, UiHelper.dp(this, 1), UiHelper.dp(this, 24)));
            card.setElevation(UiHelper.dp(this, pal.isLight ? 4 : 8));

            composerInput = new EditText(this);
            composerInput.setText(initialText);
            composerInput.setSelection(initialText.length());
            composerInput.setHint("Nova tarefa (ex: Pagar conta amanhã 14h #casa :2)");
            composerInput.setHintTextColor(pal.textDim);
            composerInput.setTextColor(pal.textPrimary);
            composerInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
            composerInput.setBackground(null);
            composerInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            composerInput.setHorizontallyScrolling(false);
            composerInput.setMaxLines(4);
            composerInput.setImeOptions(EditorInfo.IME_ACTION_SEND);
            composerInput.setPadding(UiHelper.dp(this, 4), UiHelper.dp(this, 3), UiHelper.dp(this, 4), UiHelper.dp(this, 7));

            composerInput.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    submitComposer();
                    return true;
                }
                return false;
            });

            composerInput.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    if (updatingComposerSpans) return;
                    reparseComposerAndHighlight(s);
                }
            });
            card.addView(composerInput, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout bottomRow = new LinearLayout(this);
            bottomRow.setOrientation(LinearLayout.HORIZONTAL);
            bottomRow.setGravity(Gravity.CENTER_VERTICAL);

            HorizontalScrollView toolsScroll = new HorizontalScrollView(this);
            toolsScroll.setHorizontalScrollBarEnabled(false);
            composerToolsRow = new LinearLayout(this);
            composerToolsRow.setOrientation(LinearLayout.HORIZONTAL);
            composerToolsRow.setGravity(Gravity.CENTER_VERTICAL);
            toolsScroll.addView(composerToolsRow);
            bottomRow.addView(toolsScroll, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            composerSendBtn = new FrameLayout(this);
            composerSendBtn.setBackground(UiHelper.makeRipple(pal.accentBtnBg, Color.TRANSPARENT, 0, UiHelper.dp(this, 18), pal));
            composerSendBtn.addView(new VectorIconView(this, "arrowUp", pal.accentBtnFg),
                new FrameLayout.LayoutParams(UiHelper.dp(this, 18), UiHelper.dp(this, 18), Gravity.CENTER));
            composerSendBtn.setOnClickListener(v -> {
                UiHelper.animatePress(v);
                submitComposer();
            });
            LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(UiHelper.dp(this, 36), UiHelper.dp(this, 36));
            sblp.setMarginStart(UiHelper.dp(this, 8));
            bottomRow.addView(composerSendBtn, sblp);

            card.addView(bottomRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            composerDock.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            reparseComposerAndHighlight(composerInput.getText());
        }

        private void reparseComposerAndHighlight(Editable s) {
            if (s == null) return;
            String raw = s.toString();
            lastNlp = NlpEngine.parse(raw, nlpOpts);

            updatingComposerSpans = true;
            try {
                ForegroundColorSpan[] oldFg = s.getSpans(0, s.length(), ForegroundColorSpan.class);
                for (ForegroundColorSpan sp : oldFg) s.removeSpan(sp);
                StyleSpan[] oldStyle = s.getSpans(0, s.length(), StyleSpan.class);
                for (StyleSpan sp : oldStyle) s.removeSpan(sp);
                BackgroundColorSpan[] oldBg = s.getSpans(0, s.length(), BackgroundColorSpan.class);
                for (BackgroundColorSpan sp : oldBg) s.removeSpan(sp);

                for (HighlightSpan hs : lastNlp.highlights) {
                    int st = Math.max(0, Math.min(s.length(), hs.start));
                    int en = Math.max(st, Math.min(s.length(), hs.end));
                    if (en <= st) continue;
                    int fg = pal.monoCyan;
                    switch (hs.type) {
                        case "schedule": fg = pal.monoCyan; break;
                        case "holiday": fg = pal.monoPurple; break;
                        case "exception": fg = pal.monoOrange; break;
                        case "tag": fg = pal.monoPurple; break;
                        case "priority-high": fg = pal.monoRed; break;
                        case "priority-medium": fg = pal.monoOrange; break;
                        case "priority-low": fg = pal.monoGreen; break;
                        case "draft": fg = pal.monoYellow; break;
                        case "steps": fg = pal.monoCyan; break;
                    }
                    s.setSpan(new ForegroundColorSpan(fg), st, en, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    s.setSpan(new StyleSpan(Typeface.BOLD), st, en, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            } finally {
                updatingComposerSpans = false;
            }
            renderComposerChipsAndTools();
        }

        private void renderComposerChipsAndTools() {
            if (composerChipsRow == null || composerToolsRow == null) return;
            composerChipsRow.removeAllViews();
            int gap = UiHelper.dp(this, 6);

            boolean effDraft = manualDraft || lastNlp.isDraft;
            String effDate = manualDueDate != null ? manualDueDate : lastNlp.dueDate;
            String effTime = manualDueTime != null ? manualDueTime : lastNlp.dueTime;
            RecurrenceSpec effRec = manualRecurrence != null ? manualRecurrence : lastNlp.recurrence;
            String effPrio = manualPriority != null ? manualPriority : lastNlp.priority;

            if (effDraft) {
                LinearLayout c = UiHelper.makeRemovableChip(this, pal, "fileText", "Rascunho",
                    pal.monoYellowSoft, pal.monoYellow, pal.monoYellowBorder, () -> {
                        manualDraft = false;
                        if (lastNlp.hasDraft) nlpOpts.ignoreDraft = true;
                        reparseComposerAndHighlight(composerInput.getText());
                    });
                addChipMargin(composerChipsRow, c, gap);
            }

            if (effDate != null || effTime != null) {
                String lbl = DateUtils.formatDateLabel(effDate != null ? effDate : DateUtils.todayStr(), effTime);
                LinearLayout c = UiHelper.makeRemovableChip(this, pal, "calendar", lbl,
                    pal.monoCyanSoft, pal.monoCyan, pal.monoCyanBorder, () -> {
                        manualDueDate = null;
                        manualDueTime = null;
                        if (lastNlp.hasSchedule) nlpOpts.ignoreSchedule = true;
                        reparseComposerAndHighlight(composerInput.getText());
                    });
                addChipMargin(composerChipsRow, c, gap);
            }

            if (effRec != null) {
                String rl = DateUtils.getRecurrenceLabel(effRec);
                if (rl != null) {
                    LinearLayout c = UiHelper.makeRemovableChip(this, pal, "repeat", rl,
                        pal.monoGreenSoft, pal.monoGreen, pal.monoGreenBorder, () -> {
                            manualRecurrence = null;
                            if (lastNlp.recurrence != null) nlpOpts.ignoreSchedule = true;
                            reparseComposerAndHighlight(composerInput.getText());
                        });
                    addChipMargin(composerChipsRow, c, gap);
                }
            }

            if (effPrio != null) {
                String pl = "high".equals(effPrio) ? "Alta" : ("medium".equals(effPrio) ? "Média" : "Baixa");
                LinearLayout c = UiHelper.makeRemovableChip(this, pal, "flag", pl,
                    pal.prioritySoft(effPrio), pal.priorityColor(effPrio), pal.priorityBorder(effPrio), () -> {
                        manualPriority = null;
                        if (lastNlp.hasPriority) nlpOpts.ignorePriority = true;
                        reparseComposerAndHighlight(composerInput.getText());
                    });
                addChipMargin(composerChipsRow, c, gap);
            }

            if (!lastNlp.stepTitles.isEmpty() || !manualSteps.isEmpty()) {
                int sc = manualSteps.size() + lastNlp.stepTitles.size();
                LinearLayout c = UiHelper.makeRemovableChip(this, pal, "listChecks", sc == 1 ? "1 etapa" : sc + " etapas",
                    pal.monoCyanSoft, pal.monoCyan, pal.monoCyanBorder, () -> {
                        manualSteps.clear();
                        if (lastNlp.hasSteps) nlpOpts.ignoreSteps = true;
                        reparseComposerAndHighlight(composerInput.getText());
                    });
                addChipMargin(composerChipsRow, c, gap);
            }

            for (String tn : lastNlp.tagNames) {
                LinearLayout c = UiHelper.makeRemovableChip(this, pal, "tag", "#" + tn,
                    pal.monoPurpleSoft, pal.monoPurple, pal.monoPurpleBorder, () -> {
                        nlpOpts.ignoreTags = true;
                        reparseComposerAndHighlight(composerInput.getText());
                    });
                addChipMargin(composerChipsRow, c, gap);
            }
            for (String tid : manualTagIds) {
                TagItem tg = store.getTagById(tid);
                if (tg == null) continue;
                LinearLayout c = UiHelper.makeRemovableChip(this, pal, "tag", "#" + tg.name,
                    pal.monoPurpleSoft, pal.monoPurple, pal.monoPurpleBorder, () -> {
                        manualTagIds.remove(tid);
                        renderComposerChipsAndTools();
                    });
                addChipMargin(composerChipsRow, c, gap);
            }

            if (composerChipScroll != null) {
                boolean hasChips = composerChipsRow.getChildCount() > 0;
                composerChipScroll.setVisibility(hasChips ? View.VISIBLE : View.GONE);
                LinearLayout.LayoutParams cslp = (LinearLayout.LayoutParams) composerChipScroll.getLayoutParams();
                cslp.bottomMargin = hasChips ? UiHelper.dp(this, 7) : 0;
                composerChipScroll.setLayoutParams(cslp);
            }

            // Uniform icon-only tool buttons (no pill background, no text; highlight color only when active)
            composerToolsRow.removeAllViews();
            int tGap = UiHelper.dp(this, 10);

            boolean schedActive = effDate != null || effTime != null || effRec != null;
            addChipMargin(composerToolsRow, makeComposerToolBtn("calendar", schedActive, pal.monoCyan, () -> {
                ModalDialogs.showScheduleDialog(this, pal, effDate, effTime, effRec, (d, t, r) -> {
                    manualDueDate = d;
                    manualDueTime = t;
                    manualRecurrence = r;
                    renderComposerChipsAndTools();
                });
            }), tGap);

            String pVal = effPrio != null ? effPrio : "low";
            addChipMargin(composerToolsRow, makeComposerToolBtn("flag", effPrio != null, pal.priorityColor(pVal), () -> {
                ModalDialogs.showPriorityDialog(this, pal, pVal, picked -> {
                    manualPriority = picked;
                    renderComposerChipsAndTools();
                });
            }), tGap);

            int tCount = manualTagIds.size() + lastNlp.tagNames.size();
            addChipMargin(composerToolsRow, makeComposerToolBtn("tag", tCount > 0, pal.monoPurple, () -> {
                ModalDialogs.showTagsDialog(this, pal, store, manualTagIds, sel -> {
                    manualTagIds.clear();
                    manualTagIds.addAll(sel);
                    renderComposerChipsAndTools();
                });
            }), tGap);

            int stepCount = manualSteps.size() + lastNlp.stepTitles.size();
            addChipMargin(composerToolsRow, makeComposerToolBtn("listChecks", stepCount > 0, pal.monoCyan, () -> {
                ModalDialogs.showStepsDialog(this, pal, manualSteps, updated -> {
                    manualSteps.clear();
                    manualSteps.addAll(updated);
                    renderComposerChipsAndTools();
                });
            }), tGap);

            addChipMargin(composerToolsRow, makeComposerToolBtn("fileText", effDraft, pal.monoYellow, () -> {
                manualDraft = !effDraft;
                if (!manualDraft && lastNlp.hasDraft) nlpOpts.ignoreDraft = true;
                reparseComposerAndHighlight(composerInput.getText());
            }), 0);

            boolean hasText = composerInput.getText().toString().trim().length() > 0;
            composerSendBtn.setAlpha(hasText ? 1f : 0.45f);
        }

        private View makeComposerToolBtn(String icon, boolean active, int activeColor, Runnable onClick) {
            int fg = active ? activeColor : pal.textMuted;
            FrameLayout btn = UiHelper.makeIconButton(this, pal, icon, fg,
                Color.TRANSPARENT, Color.TRANSPARENT, 19, 10f, onClick);
            btn.setLayoutParams(new LinearLayout.LayoutParams(UiHelper.dp(this, 36), UiHelper.dp(this, 36)));
            return btn;
        }

        private static void addChipMargin(LinearLayout parent, View child, int marginEndPx) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(marginEndPx);
            parent.addView(child, lp);
        }

        private void submitComposer() {
            String raw = composerInput.getText().toString().trim();
            if (raw.isEmpty()) {
                UiHelper.animatePress(composerInput);
                return;
            }
            NlpParseResult parsed = NlpEngine.parse(raw, nlpOpts);
            String title = !parsed.cleanTitle.isEmpty() ? parsed.cleanTitle : raw;

            TaskItem task = new TaskItem();
            task.id = uid("task");
            task.title = title;
            task.dueDate = manualDueDate != null ? manualDueDate : parsed.dueDate;
            task.dueTime = manualDueTime != null ? manualDueTime : parsed.dueTime;
            task.recurrence = manualRecurrence != null ? manualRecurrence.copy()
                : (parsed.recurrence != null ? parsed.recurrence.copy() : null);
            task.priority = manualPriority != null ? manualPriority
                : (parsed.priority != null ? parsed.priority : "low");
            task.isDraft = manualDraft || parsed.isDraft || "drafts".equals(activeCategory);

            if (task.dueDate == null && "calendar".equals(activeCategory) && calSelectedDate != null) {
                task.dueDate = calSelectedDate;
            }

            LinkedHashSet<String> finalTagIds = new LinkedHashSet<>(manualTagIds);
            if (tagFilterId != null) finalTagIds.add(tagFilterId);
            for (String tn : parsed.tagNames) {
                TagItem tg = store.ensureTag(this, tn);
                if (tg != null) finalTagIds.add(tg.id);
            }
            task.tags.addAll(finalTagIds);

            for (String st : parsed.stepTitles) {
                task.steps.add(new StepItem(uid("step"), st, false));
            }
            for (StepItem ms : manualSteps) {
                task.steps.add(ms.copy());
            }

            // Reset composer controls cleanly
            clearComposerState();

            if (!task.isDraft) {
                List<ConflictMatch> conflicts;
                synchronized (DATA_LOCK) {
                    conflicts = ConflictDetector.detect(task, store.tasks, null);
                }
                if (!conflicts.isEmpty()) {
                    task.isDraft = true;
                    store.addTask(this, task);
                    renderAll();
                    ModalDialogs.showConflictDialog(this, pal, task, conflicts, new ModalDialogs.ConflictDialogHandler() {
                        @Override public void onKeepDraft() {
                            showToast("Salvo em Rascunhos.", null, null);
                        }
                        @Override public void onCreateAnyway() {
                            task.isDraft = false;
                            store.updateTask(MainActivity.this, task);
                            renderAll();
                            showToast("Tarefa criada.", null, null);
                        }
                        @Override public void onOpenConflictTask(String conflictTaskId) {
                            openTaskDetail(conflictTaskId);
                        }
                    });
                    return;
                }
            }

            store.addTask(this, task);
            renderAll();
            showToast(task.isDraft ? "Salvo em Rascunhos" : "Tarefa adicionada", null, null);
        }

        private void clearComposerState() {
            manualPriority = null;
            manualDueDate = null;
            manualDueTime = null;
            manualRecurrence = null;
            manualDraft = false;
            manualTagIds.clear();
            manualSteps.clear();
            nlpOpts.ignoreDraft = false;
            nlpOpts.ignorePriority = false;
            nlpOpts.ignoreTags = false;
            nlpOpts.ignoreSchedule = false;
            nlpOpts.ignoreSteps = false;
            if (composerInput != null) composerInput.setText("");
        }

        // ==================== HAMBURGER MENU & SIDEBAR ====================
        private void buildDrawerOverlay() {
            drawerScrim = new FrameLayout(this);
            drawerScrim.setBackgroundColor(pal.bgOverlay);
            drawerScrim.setVisibility(View.GONE);
            drawerScrim.setClickable(true);
            drawerScrim.setOnClickListener(v -> toggleDrawer(false));

            drawerPanel = new LinearLayout(this);
            drawerPanel.setOrientation(LinearLayout.VERTICAL);
            drawerPanel.setBackgroundColor(pal.bgSidebar);
            drawerPanel.setClickable(true);
            drawerPanel.setElevation(UiHelper.dp(this, 16));

            FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(
                UiHelper.dp(this, 290), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END);
            drawerScrim.addView(drawerPanel, dlp);
        }

        private void toggleDrawer(boolean open) {
            if (drawerScrim == null || drawerPanel == null) return;
            drawerOpen = open;
            syncBackCallback();
            if (open) {
                hideKeyboard();
                populateMenuContainer(drawerPanel, true);
                drawerScrim.setVisibility(View.VISIBLE);
                drawerScrim.setAlpha(0f);
                drawerPanel.setTranslationX(UiHelper.dp(this, 290));
                drawerScrim.animate().alpha(1f).setDuration(180).start();
                drawerPanel.animate().translationX(0f).setDuration(210).setInterpolator(new DecelerateInterpolator()).start();
            } else {
                drawerScrim.animate().alpha(0f).setDuration(160).start();
                drawerPanel.animate().translationX(UiHelper.dp(this, 290)).setDuration(180)
                    .withEndAction(() -> drawerScrim.setVisibility(View.GONE)).start();
            }
        }

        private void populateMenuContainer(LinearLayout container, boolean isDrawer) {
            container.removeAllViews();
            CategoryCounts counts = store.getCounts();
            DailyProgress prog = store.getDailyProgress();

            // Brand header
            LinearLayout brand = new LinearLayout(this);
            brand.setOrientation(LinearLayout.HORIZONTAL);
            brand.setGravity(Gravity.CENTER_VERTICAL);
            brand.setPadding(UiHelper.dp(this, 6), UiHelper.dp(this, 2), UiHelper.dp(this, 4), UiHelper.dp(this, 12));

            VectorIconView logo = new VectorIconView(this, "logo", pal.textPrimary);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(UiHelper.dp(this, 24), UiHelper.dp(this, 24));
            llp.setMarginEnd(UiHelper.dp(this, 10));
            brand.addView(logo, llp);

            TextView appTitle = new TextView(this);
            appTitle.setText("Tarefas");
            appTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            appTitle.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            appTitle.setTextColor(pal.textPrimary);
            brand.addView(appTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            if (isDrawer) {
                FrameLayout closeBtn = new FrameLayout(this);
                closeBtn.setBackground(UiHelper.makeRipple(pal.bgSurface, pal.borderSubtle, UiHelper.dp(this, 1), UiHelper.dp(this, 12), pal));
                closeBtn.addView(new VectorIconView(this, "x", pal.textMuted),
                    new FrameLayout.LayoutParams(UiHelper.dp(this, 16), UiHelper.dp(this, 16), Gravity.CENTER));
                closeBtn.setOnClickListener(v -> toggleDrawer(false));
                brand.addView(closeBtn, new LinearLayout.LayoutParams(UiHelper.dp(this, 32), UiHelper.dp(this, 32)));
            } else {
                FrameLayout srchBtn = new FrameLayout(this);
                srchBtn.setBackground(UiHelper.makeRipple(pal.bgSurface, pal.borderSubtle, UiHelper.dp(this, 1), UiHelper.dp(this, 12), pal));
                srchBtn.addView(new VectorIconView(this, "search", pal.textPrimary),
                    new FrameLayout.LayoutParams(UiHelper.dp(this, 16), UiHelper.dp(this, 16), Gravity.CENTER));
                srchBtn.setOnClickListener(v -> openSearch());
                brand.addView(srchBtn, new LinearLayout.LayoutParams(UiHelper.dp(this, 34), UiHelper.dp(this, 34)));
            }
            container.addView(brand);

            // Scrollable grouped menu items
            ScrollView scroll = new ScrollView(this);
            scroll.setVerticalScrollBarEnabled(false);
            if (!isDrawer) scroll.setFillViewport(true);
            LinearLayout inner = new LinearLayout(this);
            inner.setOrientation(LinearLayout.VERTICAL);

            // Group 1: Principais
            LinearLayout visoesTarget = inner;
            if (isDrawer) {
                addMenuSectionLabel(inner, "VISÕES");
            } else {
                LinearLayout visoesCenter = new LinearLayout(this);
                visoesCenter.setOrientation(LinearLayout.VERTICAL);
                visoesCenter.setGravity(Gravity.CENTER_VERTICAL);
                inner.addView(visoesCenter, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                visoesTarget = visoesCenter;
            }
            addMenuItem(visoesTarget, "today", "Hoje", "sun", counts.overdue > 0 ? pal.monoRed : pal.monoYellow, counts.today, isDrawer);
            addMenuItem(visoesTarget, "scheduled", "Agendadas", "calendar", pal.monoCyan, counts.scheduled, isDrawer);
            addMenuItem(visoesTarget, "calendar", "Calendário", "calendarGrid", pal.monoPurple, 0, isDrawer);
            addMenuItem(visoesTarget, "drafts", "Rascunhos", "fileText", pal.monoOrange, counts.drafts, isDrawer);
            addMenuItem(visoesTarget, "recurring", "Recorrentes", "repeat", pal.monoGreen, counts.recurring, isDrawer);

            addMenuDivider(inner);

            // Group 2: Organização & Manutenção
            if (isDrawer) {
                addMenuSectionLabel(inner, "HISTÓRICO");
            }
            addMenuItem(inner, "archived", "Concluídas", "archive", pal.textSecondary, counts.archived, isDrawer);
            addMenuItem(inner, "trash", "Lixeira", "trash", pal.monoRed, counts.trash, isDrawer);

            addMenuDivider(inner);

            // Group 3: Progresso de hoje
            LinearLayout progCard = new LinearLayout(this);
            progCard.setOrientation(LinearLayout.VERTICAL);
            progCard.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 12));
            progCard.setBackground(UiHelper.makeBox(pal.bgSurface, pal.borderSubtle, UiHelper.dp(this, 1), UiHelper.dp(this, 16)));

            LinearLayout progTop = new LinearLayout(this);
            progTop.setOrientation(LinearLayout.HORIZONTAL);
            TextView progLbl = new TextView(this);
            progLbl.setText("Progresso de hoje");
            progLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            progLbl.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            progLbl.setTextColor(pal.textSecondary);
            progTop.addView(progLbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView progNum = new TextView(this);
            progNum.setText(prog.completed + "/" + prog.total);
            progNum.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            progNum.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            progNum.setTextColor(pal.monoGreen);
            progTop.addView(progNum);
            progCard.addView(progTop);

            FrameLayout barTrack = new FrameLayout(this);
            barTrack.setBackground(UiHelper.makeBox(pal.bgInput, Color.TRANSPARENT, 0, UiHelper.dp(this, 99)));
            LinearLayout.LayoutParams btlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 6));
            btlp.topMargin = UiHelper.dp(this, 8);
            View barFill = new View(this);
            barFill.setBackground(UiHelper.makeBox(pal.monoGreen, Color.TRANSPARENT, 0, UiHelper.dp(this, 99)));
            barTrack.addView(barFill, new FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT));
            progCard.addView(barTrack, btlp);

            barTrack.post(() -> {
                int fullW = barTrack.getWidth();
                int fillW = Math.round(fullW * (prog.percent / 100f));
                ViewGroup.LayoutParams flp = barFill.getLayoutParams();
                flp.width = fillW;
                barFill.setLayoutParams(flp);
            });

            LinearLayout.LayoutParams pclp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pclp.topMargin = UiHelper.dp(this, 4);
            pclp.bottomMargin = UiHelper.dp(this, isDrawer ? 8 : 2);
            inner.addView(progCard, pclp);

            scroll.addView(inner);
            container.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            // ALWAYS THE LAST POSITION: Configurações
            addMenuDivider(container);
            addMenuItem(container, "settings", "Configurações", "settings", pal.textPrimary, 0, isDrawer);
        }

        private void addMenuSectionLabel(LinearLayout parent, String label) {
            TextView tv = new TextView(this);
            tv.setText(label);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            tv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            tv.setTextColor(pal.textDim);
            tv.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 4), UiHelper.dp(this, 10), UiHelper.dp(this, 4));
            parent.addView(tv);
        }

        private void addMenuDivider(LinearLayout parent) {
            View div = new View(this);
            div.setBackgroundColor(pal.borderSubtle);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 1));
            lp.setMargins(UiHelper.dp(this, 6), UiHelper.dp(this, 8), UiHelper.dp(this, 6), UiHelper.dp(this, 8));
            parent.addView(div, lp);
        }

        private void addMenuItem(LinearLayout parent, String catId, String label, String icon, int tint, int badge, boolean isDrawer) {
            boolean active = catId.equals(activeCategory) || ("settings".equals(catId) && ("tags".equals(activeCategory) || "changelog".equals(activeCategory)));
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 11), UiHelper.dp(this, 12), UiHelper.dp(this, 11));
            row.setBackground(UiHelper.makeRipple(
                active ? pal.bgSurfaceActive : Color.TRANSPARENT,
                active ? pal.borderDefault : Color.TRANSPARENT,
                active ? UiHelper.dp(this, 1) : 0,
                UiHelper.dp(this, 16), pal));

            VectorIconView ic = new VectorIconView(this, icon, active ? tint : pal.textMuted);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(UiHelper.dp(this, 19), UiHelper.dp(this, 19));
            ilp.setMarginEnd(UiHelper.dp(this, 12));
            row.addView(ic, ilp);

            TextView tv = new TextView(this);
            tv.setText(label);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
            tv.setTypeface(Typeface.create(Typeface.DEFAULT, active ? Typeface.BOLD : Typeface.NORMAL));
            tv.setTextColor(active ? pal.textPrimary : pal.textSecondary);
            row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            if (badge > 0) {
                TextView bv = new TextView(this);
                bv.setText(String.valueOf(badge));
                bv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                bv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                bv.setTextColor(active ? pal.accentBtnFg : pal.textMuted);
                bv.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 2), UiHelper.dp(this, 8), UiHelper.dp(this, 2));
                bv.setBackground(UiHelper.makeBox(active ? pal.accentBtnBg : pal.bgInput, Color.TRANSPARENT, 0, UiHelper.dp(this, 99)));
                row.addView(bv);
            }

            row.setOnClickListener(v -> {
                UiHelper.animatePress(v);
                if (selectedTaskId != null || (detailOverlay != null && detailOverlay.getVisibility() == View.VISIBLE)) {
                    closeTaskDetail(true);
                }
                if (searchOpen) closeSearch();
                activeCategory = catId;
                tagFilterId = null;
                if (isDrawer) toggleDrawer(false);
                renderAll();
            });

            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = UiHelper.dp(this, 3);
            parent.addView(row, rlp);
        }

        // ==================== SEARCH OVERLAY ====================
        private void buildSearchOverlay() {
            searchOverlay = new FrameLayout(this);
            searchOverlay.setBackgroundColor(pal.bgCanvas);
            searchOverlay.setVisibility(View.GONE);
            searchOverlay.setClickable(true);

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);

            LinearLayout topBar = new LinearLayout(this);
            topBar.setOrientation(LinearLayout.HORIZONTAL);
            topBar.setGravity(Gravity.CENTER_HORIZONTAL);
            topBar.setBackgroundColor(pal.bgChrome);
            topBar.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 10));

            MaxWidthLinearLayout topBarInner = new MaxWidthLinearLayout(this, 680);
            topBarInner.setOrientation(LinearLayout.HORIZONTAL);
            topBarInner.setGravity(Gravity.CENTER_VERTICAL);

            FrameLayout backBtn = makeHeaderIconBtn("arrowLeft", this::closeSearch);
            LinearLayout.LayoutParams bblp = new LinearLayout.LayoutParams(UiHelper.dp(this, 40), UiHelper.dp(this, 40));
            bblp.setMarginEnd(UiHelper.dp(this, 8));
            topBarInner.addView(backBtn, bblp);

            searchInput = new EditText(this);
            searchInput.setHint("Buscar tarefas, #tags, datas...");
            searchInput.setHintTextColor(pal.textDim);
            searchInput.setTextColor(pal.textPrimary);
            searchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            searchInput.setSingleLine(true);
            searchInput.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 10), UiHelper.dp(this, 14), UiHelper.dp(this, 10));
            searchInput.setBackground(UiHelper.makeBox(pal.bgInput, pal.borderSubtle, UiHelper.dp(this, 1), UiHelper.dp(this, 16)));
            searchInput.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    searchQuery = s.toString();
                    renderSearchResults();
                }
            });
            topBarInner.addView(searchInput, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            FrameLayout clearBtn = makeHeaderIconBtn("x", () -> searchInput.setText(""));
            LinearLayout.LayoutParams cblp = new LinearLayout.LayoutParams(UiHelper.dp(this, 40), UiHelper.dp(this, 40));
            cblp.setMarginStart(UiHelper.dp(this, 8));
            topBarInner.addView(clearBtn, cblp);

            topBar.addView(topBarInner, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            col.addView(topBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            ScrollView sv = new ScrollView(this);
            sv.setVerticalScrollBarEnabled(false);
            searchResultsList = new MaxWidthLinearLayout(this, 680);
            searchResultsList.setOrientation(LinearLayout.VERTICAL);
            searchResultsList.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 14), UiHelper.dp(this, 14), UiHelper.dp(this, 24));
            sv.addView(searchResultsList, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
            col.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            searchOverlay.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        private void openSearch() {
            if (selectedTaskId != null || (detailOverlay != null && detailOverlay.getVisibility() == View.VISIBLE)) {
                closeTaskDetail(true);
            }
            searchOpen = true;
            syncBackCallback();
            searchOverlay.setVisibility(View.VISIBLE);
            searchOverlay.setAlpha(0f);
            searchOverlay.animate().alpha(1f).setDuration(160).start();
            renderSearchResults();
            searchInput.requestFocus();
            showKeyboard(searchInput);
        }

        private void closeSearch() {
            searchOpen = false;
            syncBackCallback();
            hideKeyboard();
            searchOverlay.animate().alpha(0f).setDuration(140).withEndAction(() -> searchOverlay.setVisibility(View.GONE)).start();
        }

        private void renderSearchResults() {
            if (searchResultsList == null) return;
            searchResultsList.removeAllViews();
            String q = searchQuery != null ? searchQuery.trim() : "";
            String normQ = normalizeText(q);

            List<TagItem> tagList;
            synchronized (DATA_LOCK) {
                tagList = new ArrayList<>(store.tags);
            }
            if (!tagList.isEmpty()) {
                TextView tagsLbl = new TextView(this);
                tagsLbl.setText("TAGS");
                tagsLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
                tagsLbl.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                tagsLbl.setTextColor(pal.textDim);
                tagsLbl.setPadding(UiHelper.dp(this, 4), UiHelper.dp(this, 4), UiHelper.dp(this, 4), UiHelper.dp(this, 8));
                searchResultsList.addView(tagsLbl);

                FlowLayout tagsFlow = new FlowLayout(this, 8f, 8f);
                for (TagItem tg : tagList) {
                    String tagToken = "#" + tg.name;
                    String normToken = normalizeText(tagToken);
                    boolean active = !normQ.isEmpty() && normQ.equals(normToken);
                    LinearLayout pill = UiHelper.makeChipButton(this, pal, "tag", tagToken,
                        active ? pal.monoPurple : pal.monoPurpleSoft,
                        active ? pal.textInverse : pal.monoPurple,
                        active ? pal.monoPurple : pal.monoPurpleBorder, () -> {
                            if (searchInput != null) {
                                if (active) {
                                    searchInput.setText("");
                                } else {
                                    searchInput.setText(tagToken);
                                    searchInput.setSelection(tagToken.length());
                                }
                            }
                        });
                    tagsFlow.addView(pill);
                }
                LinearLayout.LayoutParams tflp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                tflp.bottomMargin = UiHelper.dp(this, 14);
                searchResultsList.addView(tagsFlow, tflp);
            }

            if (q.isEmpty()) {
                TextView hint = new TextView(this);
                hint.setText("Digite um termo, prioridade (:3, :2, :1), data ou toque em uma tag acima para buscar em todas as tarefas.");
                hint.setTextColor(pal.textMuted);
                hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                hint.setPadding(UiHelper.dp(this, 4), UiHelper.dp(this, 4), UiHelper.dp(this, 4), UiHelper.dp(this, 8));
                searchResultsList.addView(hint);
                return;
            }
            List<TaskItem> hits;
            synchronized (DATA_LOCK) {
                hits = SearchEngine.search(q, store.tasks, store.tags);
            }
            TextView countTv = new TextView(this);
            countTv.setText(hits.size() == 1 ? "1 resultado" : hits.size() + " resultados");
            countTv.setTextColor(pal.textMuted);
            countTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            countTv.setPadding(UiHelper.dp(this, 4), 0, UiHelper.dp(this, 4), UiHelper.dp(this, 10));
            searchResultsList.addView(countTv);

            if (hits.isEmpty()) {
                searchResultsList.addView(makeEmptyState("search", "Nada encontrado", "Tente buscar por outro termo ou #tag."));
            } else {
                for (TaskItem t : hits) {
                    addTaskCardToContainer(searchResultsList, t, false);
                }
            }
        }

        // ==================== RENDERING ORCHESTRATION ====================
        private void renderAll() {
            syncBackCallback();
            if (isWideLayout() && tabletSidebar != null) {
                populateMenuContainer(tabletSidebar, false);
            }
            updateHeader();
            boolean showComposer = !("archived".equals(activeCategory) || "trash".equals(activeCategory)
                || "settings".equals(activeCategory) || "tags".equals(activeCategory) || "changelog".equals(activeCategory))
                && selectedTaskId == null && !searchOpen;
            composerDock.setVisibility(showComposer ? View.VISIBLE : View.GONE);
            applyInsetsToLayout();

            titleBindings.clear();
            contentHost.removeAllViews();
            if ("calendar".equals(activeCategory)) {
                renderCalendarView();
            } else if ("settings".equals(activeCategory)) {
                renderSettingsView();
            } else if ("tags".equals(activeCategory)) {
                renderTagsManagerView();
            } else if ("changelog".equals(activeCategory)) {
                renderChangelogView();
            } else {
                renderTaskListView();
            }
            if (searchOpen) renderSearchResults();
            if (selectedTaskId != null) renderTaskDetailOverlay();
        }

        private void updateHeader() {
            if (headerTitleView == null || headerSubtitleView == null) return;
            boolean isSettingsSubpage = "tags".equals(activeCategory) || "changelog".equals(activeCategory);
            String title;
            String sub = "";
            switch (activeCategory) {
                case "today":
                    title = "Hoje";
                    sub = DateUtils.formatDateFull(DateUtils.todayStr());
                    break;
                case "scheduled": title = "Agendadas"; break;
                case "calendar":
                    title = "Calendário";
                    sub = DateUtils.formatMonthYear(calYear, calMonth0);
                    break;
                case "drafts": title = "Rascunhos"; break;
                case "recurring": title = "Recorrentes"; break;
                case "archived": title = "Concluídas"; break;
                case "trash": title = "Lixeira"; break;
                case "settings": title = "Configurações"; break;
                case "tags": title = "Gerenciar tags"; break;
                case "changelog":
                    title = "Changelog";
                    sub = "Versão 4.3.0";
                    break;
                default: title = "Tarefas"; break;
            }
            if (mobileLeftBtnSlot != null) {
                mobileLeftBtnSlot.removeAllViews();
                FrameLayout leftBtn = makeHeaderIconBtn(isSettingsSubpage ? "arrowLeft" : "search", () -> {
                    if (isSettingsSubpage) {
                        activeCategory = "settings";
                        renderAll();
                    } else {
                        openSearch();
                    }
                });
                mobileLeftBtnSlot.addView(leftBtn, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
            if (wideBackBtn != null) {
                wideBackBtn.setVisibility(isSettingsSubpage ? View.VISIBLE : View.GONE);
            }
            headerTitleView.setText(title);
            headerSubtitleView.setText(sub);
            headerSubtitleView.setVisibility(sub.isEmpty() ? View.GONE : View.VISIBLE);
            if (wideHeaderTitle != null) wideHeaderTitle.setText(title);
            if (wideHeaderSubtitle != null) {
                wideHeaderSubtitle.setText(sub);
                wideHeaderSubtitle.setVisibility(sub.isEmpty() ? View.GONE : View.VISIBLE);
            }
        }

        // ==================== TASK LIST VIEW ====================
        private void renderTaskListView() {
            ScrollView sv = new ScrollView(this);
            sv.setVerticalScrollBarEnabled(false);
            LinearLayout col = new MaxWidthLinearLayout(this, 680);
            col.setOrientation(LinearLayout.VERTICAL);
            int pad = UiHelper.dp(this, 14);
            col.setPadding(pad, pad, pad, UiHelper.dp(this, 24));
            sv.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
            contentHost.addView(sv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            if (tagFilterId != null) {
                TagItem tg = store.getTagById(tagFilterId);
                if (tg != null) {
                    LinearLayout banner = new LinearLayout(this);
                    banner.setOrientation(LinearLayout.HORIZONTAL);
                    banner.setGravity(Gravity.CENTER_VERTICAL);
                    banner.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 10));
                    banner.setBackground(UiHelper.makeBox(pal.monoPurpleSoft, pal.monoPurpleBorder, UiHelper.dp(this, 1), UiHelper.dp(this, 14)));
                    TextView tv = new TextView(this);
                    tv.setText("Filtrando por #" + tg.name);
                    tv.setTextColor(pal.monoPurple);
                    tv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                    tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                    banner.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    banner.addView(UiHelper.makeChipButton(this, pal, "x", "Limpar", pal.bgSurface, pal.textPrimary, pal.borderSubtle, () -> {
                        tagFilterId = null;
                        renderAll();
                    }));
                    LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    blp.bottomMargin = UiHelper.dp(this, 10);
                    col.addView(banner, blp);
                }
            }

            if ("today".equals(activeCategory) && !store.notificationsEnabled && !notifBannerDismissed) {
                LinearLayout nBanner = new LinearLayout(this);
                nBanner.setOrientation(LinearLayout.HORIZONTAL);
                nBanner.setGravity(Gravity.CENTER_VERTICAL);
                nBanner.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 10));
                nBanner.setBackground(UiHelper.makeBox(pal.monoYellowSoft, pal.monoYellowBorder, UiHelper.dp(this, 1), UiHelper.dp(this, 16)));
                VectorIconView bell = new VectorIconView(this, "bell", pal.monoYellow);
                LinearLayout.LayoutParams bilp = new LinearLayout.LayoutParams(UiHelper.dp(this, 18), UiHelper.dp(this, 18));
                bilp.setMarginEnd(UiHelper.dp(this, 10));
                nBanner.addView(bell, bilp);

                TextView msg = new TextView(this);
                msg.setText("Receber alertas nos horários das tarefas");
                msg.setTextColor(pal.textPrimary);
                msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                nBanner.addView(msg, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                LinearLayout actBtn = UiHelper.makeChipButton(this, pal, null, "Ativar", pal.accentBtnBg, pal.accentBtnFg, Color.TRANSPARENT, () -> requestAndEnableNotifications());
                LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                alp.setMarginEnd(UiHelper.dp(this, 6));
                nBanner.addView(actBtn, alp);

                FrameLayout closeNotifBtn = UiHelper.makeIconButton(this, pal, "x", pal.textMuted,
                    Color.TRANSPARENT, Color.TRANSPARENT, 15, 999f, () -> {
                        notifBannerDismissed = true;
                        renderAll();
                    });
                nBanner.addView(closeNotifBtn, new LinearLayout.LayoutParams(UiHelper.dp(this, 30), UiHelper.dp(this, 30)));

                LinearLayout.LayoutParams nblp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                nblp.bottomMargin = UiHelper.dp(this, 10);
                col.addView(nBanner, nblp);
            }

            if ("today".equals(activeCategory)) {
                DailyProgress dp = store.getDailyProgress();
                if (dp.total > 0) {
                    LinearLayout progStrip = new LinearLayout(this);
                    progStrip.setOrientation(LinearLayout.VERTICAL);
                    progStrip.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 11), UiHelper.dp(this, 14), UiHelper.dp(this, 12));
                    progStrip.setBackground(UiHelper.makeBox(pal.bgSurface, pal.borderSubtle, UiHelper.dp(this, 1), UiHelper.dp(this, 16)));

                    LinearLayout pTop = new LinearLayout(this);
                    pTop.setOrientation(LinearLayout.HORIZONTAL);
                    pTop.setGravity(Gravity.CENTER_VERTICAL);

                    TextView pLabel = new TextView(this);
                    pLabel.setText(dp.pending == 0 ? "Tudo concluído hoje!" : "Progresso de hoje");
                    pLabel.setTextColor(pal.textSecondary);
                    pLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                    pLabel.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                    pTop.addView(pLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    TextView pCount = new TextView(this);
                    pCount.setText(dp.completed + "/" + dp.total + " · " + dp.percent + "%");
                    pCount.setTextColor(pal.monoGreen);
                    pCount.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                    pCount.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                    pTop.addView(pCount);
                    progStrip.addView(pTop);

                    FrameLayout track = new FrameLayout(this);
                    track.setBackground(UiHelper.makeBox(pal.bgInput, Color.TRANSPARENT, 0, UiHelper.dp(this, 99)));
                    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 5));
                    tlp.topMargin = UiHelper.dp(this, 8);
                    View fill = new View(this);
                    fill.setBackground(UiHelper.makeBox(pal.monoGreen, Color.TRANSPARENT, 0, UiHelper.dp(this, 99)));
                    track.addView(fill, new FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT));
                    progStrip.addView(track, tlp);

                    track.post(() -> {
                        int fullW = track.getWidth();
                        int fillW = Math.round(fullW * (dp.percent / 100f));
                        ViewGroup.LayoutParams flp = fill.getLayoutParams();
                        flp.width = fillW;
                        fill.setLayoutParams(flp);
                    });

                    LinearLayout.LayoutParams pslp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    pslp.bottomMargin = UiHelper.dp(this, 10);
                    col.addView(progStrip, pslp);
                }
            }

            if ("today".equals(activeCategory)) {
                List<TaskItem> overdue = store.getOverdueTasks();
                if (!overdue.isEmpty()) {
                    LinearLayout oCard = new LinearLayout(this);
                    oCard.setOrientation(LinearLayout.HORIZONTAL);
                    oCard.setGravity(Gravity.CENTER_VERTICAL);
                    oCard.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 10));
                    oCard.setBackground(UiHelper.makeBox(pal.bgOverdue, pal.borderOverdue, UiHelper.dp(this, 1), UiHelper.dp(this, 16)));
                    VectorIconView al = new VectorIconView(this, "alert", pal.monoRed);
                    LinearLayout.LayoutParams alLp = new LinearLayout.LayoutParams(UiHelper.dp(this, 18), UiHelper.dp(this, 18));
                    alLp.setMarginEnd(UiHelper.dp(this, 10));
                    oCard.addView(al, alLp);
                    TextView otv = new TextView(this);
                    otv.setText(overdue.size() == 1 ? "1 tarefa em atraso" : overdue.size() + " tarefas em atraso");
                    otv.setTextColor(pal.monoRed);
                    otv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                    otv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                    oCard.addView(otv);
                    LinearLayout.LayoutParams oclp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    oclp.bottomMargin = UiHelper.dp(this, 10);
                    col.addView(oCard, oclp);
                }
            }

            if ("drafts".equals(activeCategory)) {
                TextView info = new TextView(this);
                info.setText("Rascunhos são criados com ! no início ou quando há conflito com tarefas existentes.");
                info.setTextColor(pal.textMuted);
                info.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                info.setPadding(UiHelper.dp(this, 4), 0, UiHelper.dp(this, 4), UiHelper.dp(this, 10));
                col.addView(info);
            }

            List<TaskItem> list = store.getTasksForCategory(activeCategory, tagFilterId);

            if ("trash".equals(activeCategory) && !list.isEmpty()) {
                LinearLayout tBanner = new LinearLayout(this);
                tBanner.setOrientation(LinearLayout.HORIZONTAL);
                tBanner.setGravity(Gravity.CENTER_VERTICAL);
                tBanner.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 10));
                tBanner.setBackground(UiHelper.makeBox(pal.monoRedSoft, pal.monoRedBorder, UiHelper.dp(this, 1), UiHelper.dp(this, 16)));
                TextView tv = new TextView(this);
                tv.setText("Itens removidos automaticamente após 30 dias.");
                tv.setTextColor(pal.textSecondary);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                tBanner.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                tBanner.addView(UiHelper.makeChipButton(this, pal, "trash", "Esvaziar", pal.monoRedSoft, pal.monoRed, pal.monoRedBorder, () -> {
                    ModalDialogs.showConfirmDialog(this, pal, "Esvaziar lixeira",
                        "Excluir permanentemente todas as tarefas na lixeira?", "Esvaziar", true, () -> {
                            store.emptyTrash(this);
                            renderAll();
                            showToast("Lixeira esvaziada.", null, null);
                        });
                }));
                LinearLayout.LayoutParams tblp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                tblp.bottomMargin = UiHelper.dp(this, 10);
                col.addView(tBanner, tblp);
            }

            if (list.isEmpty()) {
                col.addView(makeCategoryEmptyState());
            } else {
                for (int i = 0; i < list.size(); i++) {
                    View card = addTaskCardToContainer(col, list.get(i), true);
                    if (i < 8) UiHelper.fadeSlideUp(card, i * 18);
                }
            }
        }

        private View makeCategoryEmptyState() {
            switch (activeCategory) {
                case "today": return makeEmptyState("sun", "Tudo livre por hoje", "Use a barra abaixo para adicionar uma tarefa com data, #tag ou :1/:2/:3.");
                case "scheduled": return makeEmptyState("calendar", "Nenhuma tarefa agendada", "Agende usando datas naturais como \"amanhã 14h\" ou \"sexta\".");
                case "drafts": return makeEmptyState("fileText", "Nenhum rascunho", "Comece uma tarefa com ! para guardá-la em rascunhos.");
                case "recurring": return makeEmptyState("repeat", "Sem tarefas recorrentes", "Experimente \"todo dia\", \"dias úteis\" ou \"toda segunda e quarta\".");
                case "archived": return makeEmptyState("archive", "Nenhuma tarefa concluída", "Conclua tarefas tocando no círculo ou deslizando um card para a direita.");
                case "trash": return makeEmptyState("trash", "Lixeira vazia", "Tarefas excluídas ficam aqui por 30 dias antes da remoção definitiva.");
                default: return makeEmptyState("check", "Sem tarefas", "");
            }
        }

        private LinearLayout makeEmptyState(String icon, String title, String desc) {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER_HORIZONTAL);
            box.setPadding(UiHelper.dp(this, 24), UiHelper.dp(this, 44), UiHelper.dp(this, 24), UiHelper.dp(this, 44));

            FrameLayout icWrap = new FrameLayout(this);
            icWrap.setBackground(UiHelper.makeBox(pal.bgSurface, pal.borderSubtle, UiHelper.dp(this, 1), UiHelper.dp(this, 20)));
            icWrap.addView(new VectorIconView(this, icon, pal.monoYellow),
                new FrameLayout.LayoutParams(UiHelper.dp(this, 26), UiHelper.dp(this, 26), Gravity.CENTER));
            LinearLayout.LayoutParams iwp = new LinearLayout.LayoutParams(UiHelper.dp(this, 56), UiHelper.dp(this, 56));
            iwp.bottomMargin = UiHelper.dp(this, 14);
            box.addView(icWrap, iwp);

            TextView t = new TextView(this);
            t.setText(title);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            t.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            t.setTextColor(pal.textPrimary);
            t.setGravity(Gravity.CENTER);
            box.addView(t);

            if (desc != null && !desc.isEmpty()) {
                TextView d = new TextView(this);
                d.setText(desc);
                d.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                d.setTextColor(pal.textMuted);
                d.setGravity(Gravity.CENTER);
                d.setLineSpacing(UiHelper.dp(this, 3), 1f);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                dlp.topMargin = UiHelper.dp(this, 6);
                box.addView(d, dlp);
            }
            return box;
        }

        // ==================== TASK CARD + SWIPE GESTURES ====================
        private View addTaskCardToContainer(LinearLayout container, TaskItem task, boolean enableSwipe) {
            Calendar now = Calendar.getInstance();
            boolean isTrash = task.deletedAt != null;
            boolean isOverdue = !task.isProjectedOccurrence && DateUtils.isTaskOverdue(task, now);
            int overdueCount = isOverdue ? DateUtils.getTaskOverdueCount(task, now) : 0;

            FrameLayout swipeHost = new FrameLayout(this);
            LinearLayout.LayoutParams hostLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            hostLp.bottomMargin = UiHelper.dp(this, 8);

            // Background swipe action reveal layer
            FrameLayout revealBg = new FrameLayout(this);
            revealBg.setVisibility(View.INVISIBLE);

            TextView leftActionTv = new TextView(this);
            leftActionTv.setText(isTrash ? "Restaurar" : (task.completed ? "Reabrir" : "Concluir"));
            leftActionTv.setTextColor(pal.monoGreen);
            leftActionTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            leftActionTv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            FrameLayout.LayoutParams lalp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.START | Gravity.CENTER_VERTICAL);
            lalp.setMarginStart(UiHelper.dp(this, 18));
            revealBg.addView(leftActionTv, lalp);

            TextView rightActionTv = new TextView(this);
            rightActionTv.setText(isTrash ? "Excluir" : "Lixeira");
            rightActionTv.setTextColor(pal.monoRed);
            rightActionTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            rightActionTv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            FrameLayout.LayoutParams ralp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.END | Gravity.CENTER_VERTICAL);
            ralp.setMarginEnd(UiHelper.dp(this, 18));
            revealBg.addView(rightActionTv, ralp);

            swipeHost.addView(revealBg, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            // Foreground Task Card
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            int px = UiHelper.dp(this, 13);
            int py = UiHelper.dp(this, 12);
            card.setPadding(UiHelper.dp(this, 6), py, px, py);
            int bgCol = isOverdue ? pal.bgOverdue : pal.bgSurface;
            int bdCol = isOverdue ? pal.borderOverdue : pal.borderSubtle;
            card.setBackground(UiHelper.makeRipple(bgCol, bdCol, UiHelper.dp(this, 1), UiHelper.dp(this, 18), pal));
            if (task.isProjectedOccurrence) card.setAlpha(0.82f);

            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.TOP);

            // Leading Priority Radio / Check button with generous 38dp touch target
            FrameLayout checkHit = new FrameLayout(this);
            LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(UiHelper.dp(this, 38), UiHelper.dp(this, 38));
            chLp.topMargin = UiHelper.dp(this, -6);
            chLp.setMarginEnd(UiHelper.dp(this, 2));

            if (isTrash) {
                FrameLayout trashBadge = new FrameLayout(this);
                trashBadge.setBackground(UiHelper.makeBox(pal.monoRedSoft, Color.TRANSPARENT, 0, UiHelper.dp(this, 99)));
                trashBadge.addView(new VectorIconView(this, "trash", pal.monoRed),
                    new FrameLayout.LayoutParams(UiHelper.dp(this, 12), UiHelper.dp(this, 12), Gravity.CENTER));
                checkHit.addView(trashBadge, new FrameLayout.LayoutParams(UiHelper.dp(this, 22), UiHelper.dp(this, 22), Gravity.CENTER));
            } else {
                int pColor = pal.priorityColor(task.priority);
                FrameLayout checkCircle = new FrameLayout(this);
                GradientDrawable circleBg = new GradientDrawable();
                circleBg.setShape(GradientDrawable.OVAL);
                if (task.completed) {
                    circleBg.setColor(pal.monoGreen);
                } else {
                    circleBg.setColor(pal.prioritySoft(task.priority));
                    circleBg.setStroke(UiHelper.dp(this, 2), pColor);
                }
                checkCircle.setBackground(circleBg);
                if (task.completed) {
                    checkCircle.addView(new VectorIconView(this, "check", pal.textInverse),
                        new FrameLayout.LayoutParams(UiHelper.dp(this, 13), UiHelper.dp(this, 13), Gravity.CENTER));
                }
                checkHit.addView(checkCircle, new FrameLayout.LayoutParams(UiHelper.dp(this, 22), UiHelper.dp(this, 22), Gravity.CENTER));
                checkHit.setBackground(UiHelper.makeRipple(Color.TRANSPARENT, Color.TRANSPARENT, 0, UiHelper.dp(this, 99), pal));
                checkHit.setOnClickListener(v -> {
                    UiHelper.animatePress(checkCircle);
                    v.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);
                    requestCompleteOrReopenTask(task);
                });
            }
            topRow.addView(checkHit, chLp);

            // Middle content column
            LinearLayout bodyCol = new LinearLayout(this);
            bodyCol.setOrientation(LinearLayout.VERTICAL);

            TextView titleTv = new TextView(this);
            titleTv.setText(DateUtils.formatDynamicTitle(task, now));
            titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            titleTv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            titleTv.setTextColor(task.completed ? pal.textMuted : pal.textPrimary);
            if (task.completed) titleTv.setPaintFlags(titleTv.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            titleBindings.add(new TitleBinding(titleTv, task));
            bodyCol.addView(titleTv);

            if (task.details != null && !task.details.trim().isEmpty()) {
                TextView detTv = new TextView(this);
                detTv.setText(task.details.trim());
                detTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                detTv.setTextColor(pal.textMuted);
                detTv.setMaxLines(2);
                detTv.setEllipsize(TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams dtlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                dtlp.topMargin = UiHelper.dp(this, 3);
                bodyCol.addView(detTv, dtlp);
            }

            // Inline Steps on card
            if (!task.steps.isEmpty()) {
                LinearLayout stepsCol = new LinearLayout(this);
                stepsCol.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams sclp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                sclp.topMargin = UiHelper.dp(this, 7);
                int maxPreview = Math.min(4, task.steps.size());
                for (int si = 0; si < maxPreview; si++) {
                    StepItem st = task.steps.get(si);
                    LinearLayout sRow = new LinearLayout(this);
                    sRow.setOrientation(LinearLayout.HORIZONTAL);
                    sRow.setGravity(Gravity.CENTER_VERTICAL);
                    sRow.setPadding(0, UiHelper.dp(this, 3), 0, UiHelper.dp(this, 3));

                    FrameLayout box = new FrameLayout(this);
                    GradientDrawable bGd = new GradientDrawable();
                    bGd.setShape(GradientDrawable.RECTANGLE);
                    bGd.setCornerRadius(UiHelper.dp(this, 5));
                    if (st.completed) bGd.setColor(pal.monoCyan);
                    else bGd.setStroke(UiHelper.dp(this, 1.5f), pal.textDim);
                    box.setBackground(bGd);
                    if (st.completed) {
                        box.addView(new VectorIconView(this, "check", pal.textInverse),
                            new FrameLayout.LayoutParams(UiHelper.dp(this, 10), UiHelper.dp(this, 10), Gravity.CENTER));
                    }
                    LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(UiHelper.dp(this, 15), UiHelper.dp(this, 15));
                    blp.setMarginEnd(UiHelper.dp(this, 7));
                    sRow.addView(box, blp);

                    TextView sTv = new TextView(this);
                    sTv.setText(st.title);
                    sTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                    sTv.setTextColor(st.completed ? pal.textDim : pal.textSecondary);
                    if (st.completed) sTv.setPaintFlags(sTv.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                    sRow.addView(sTv);

                    sRow.setOnClickListener(v -> {
                        store.toggleStep(this, task.id, st.id);
                        renderAll();
                    });
                    stepsCol.addView(sRow);
                }
                if (task.steps.size() > maxPreview) {
                    TextView moreSteps = new TextView(this);
                    moreSteps.setText("+" + (task.steps.size() - maxPreview) + " etapas...");
                    moreSteps.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                    moreSteps.setTextColor(pal.monoCyan);
                    stepsCol.addView(moreSteps);
                }
                bodyCol.addView(stepsCol, sclp);
            }

            // Wrapping Metadata Badges Row (FlowLayout)
            FlowLayout metaRow = new FlowLayout(this, 5f, 5f);

            if (task.isDraft) {
                metaRow.addView(makeSmallBadge(null, "Rascunho", pal.monoYellowSoft, pal.monoYellow, Color.TRANSPARENT, null));
            }
            if (task.isProjectedOccurrence) {
                metaRow.addView(makeSmallBadge("calendar", "Prevista", pal.monoPurpleSoft, pal.monoPurple, Color.TRANSPARENT, null));
            }
            if (task.dueDate != null) {
                String today = DateUtils.todayStr();
                int dBg = isOverdue ? pal.monoRedSoft : (task.dueDate.equals(today) ? pal.monoYellowSoft : pal.bgInput);
                int dFg = isOverdue ? pal.monoRed : (task.dueDate.equals(today) ? pal.monoYellow : pal.textSecondary);
                int dBd = isOverdue ? pal.monoRedBorder : Color.TRANSPARENT;
                String lbl = DateUtils.formatDateLabel(task.dueDate, task.dueTime);
                if (overdueCount > 1) lbl += " (" + overdueCount + "x)";
                metaRow.addView(makeSmallBadge("clock", lbl, dBg, dFg, dBd, null));
            }
            if (task.recurrence != null) {
                String rl = DateUtils.getRecurrenceLabel(task.recurrence);
                if (rl != null) {
                    metaRow.addView(makeSmallBadge("repeat", rl, pal.monoGreenSoft, pal.monoGreen, Color.TRANSPARENT, null));
                }
            }
            for (String tid : task.tags) {
                TagItem tg = store.getTagById(tid);
                if (tg == null) continue;
                boolean activeFilter = tid.equals(tagFilterId);
                metaRow.addView(makeSmallBadge("tag", "#" + tg.name,
                    activeFilter ? pal.monoPurple : pal.monoPurpleSoft,
                    activeFilter ? pal.textInverse : pal.monoPurple,
                    activeFilter ? pal.monoPurple : Color.TRANSPARENT, () -> {
                        tagFilterId = tid.equals(tagFilterId) ? null : tid;
                        renderAll();
                    }));
            }
            if (isTrash) {
                int rem = DateUtils.daysRemainingInTrash(task.deletedAt);
                metaRow.addView(makeSmallBadge("trash", "Restam " + rem + "d",
                    pal.monoRedSoft, pal.monoRed, Color.TRANSPARENT, null));
                metaRow.addView(makeSmallBadge("rotateCcw", "Restaurar",
                    pal.monoGreenSoft, pal.monoGreen, Color.TRANSPARENT, () -> {
                        store.restoreTask(this, task.id);
                        renderAll();
                        showToast("Tarefa restaurada.", null, null);
                    }));
                metaRow.addView(makeSmallBadge("x", "Excluir",
                    pal.monoRedSoft, pal.monoRed, pal.monoRedBorder, () -> {
                        store.permanentlyDeleteTask(this, task.id);
                        renderAll();
                        showToast("Excluída definitivamente.", null, null);
                    }));
            }

            if (metaRow.getChildCount() > 0) {
                LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                mlp.topMargin = UiHelper.dp(this, 8);
                bodyCol.addView(metaRow, mlp);
            }

            topRow.addView(bodyCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            // Overflow actions menu
            FrameLayout moreBtn = new FrameLayout(this);
            moreBtn.setBackground(UiHelper.makeRipple(Color.TRANSPARENT, Color.TRANSPARENT, 0, UiHelper.dp(this, 12), pal));
            moreBtn.addView(new VectorIconView(this, "moreVertical", pal.textMuted),
                new FrameLayout.LayoutParams(UiHelper.dp(this, 16), UiHelper.dp(this, 16), Gravity.CENTER));
            moreBtn.setOnClickListener(v -> showTaskContextMenu(v, task));
            topRow.addView(moreBtn, new LinearLayout.LayoutParams(UiHelper.dp(this, 30), UiHelper.dp(this, 30)));

            card.addView(topRow);
            swipeHost.addView(card, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            // Click & Swipe physics
            if (enableSwipe && !task.isProjectedOccurrence) {
                final float touchSlop = UiHelper.dp(this, 12);
                final float threshold = UiHelper.dp(this, 86);
                final float[] startXY = new float[2];
                final boolean[] dragging = new boolean[1];

                card.setOnTouchListener((v, ev) -> {
                    switch (ev.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            startXY[0] = ev.getRawX();
                            startXY[1] = ev.getRawY();
                            dragging[0] = false;
                            return false;
                        case MotionEvent.ACTION_MOVE:
                            float dx = ev.getRawX() - startXY[0];
                            float dy = ev.getRawY() - startXY[1];
                            if (!dragging[0] && Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy) * 1.25f) {
                                dragging[0] = true;
                                v.cancelLongPress();
                                if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);
                                revealBg.setVisibility(View.VISIBLE);
                            }
                            if (dragging[0]) {
                                float clamped = Math.max(-threshold * 1.4f, Math.min(threshold * 1.4f, dx));
                                v.setTranslationX(clamped);
                                boolean right = clamped > 0;
                                leftActionTv.setVisibility(right ? View.VISIBLE : View.INVISIBLE);
                                rightActionTv.setVisibility(right ? View.INVISIBLE : View.VISIBLE);
                                revealBg.setBackground(UiHelper.makeBox(
                                    right ? pal.monoGreenSoft : pal.monoRedSoft,
                                    right ? pal.monoGreenBorder : pal.monoRedBorder,
                                    UiHelper.dp(this, 1), UiHelper.dp(this, 16)));
                                return true;
                            }
                            return false;
                        case MotionEvent.ACTION_UP:
                        case MotionEvent.ACTION_CANCEL:
                            if (dragging[0]) {
                                float tx = v.getTranslationX();
                                if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(false);
                                if (tx >= threshold) {
                                    final TaskItem beforeArchive = task.copy();
                                    int pendingSteps = (!isTrash && !task.completed) ? countIncompleteSteps(task) : 0;
                                    if (pendingSteps > 0) {
                                        v.animate().translationX(0f).setDuration(180).setInterpolator(new OvershootInterpolator(1.2f))
                                            .withEndAction(() -> revealBg.setVisibility(View.INVISIBLE)).start();
                                        ModalDialogs.showIncompleteStepsConfirmDialog(this, pal, pendingSteps, () -> {
                                            store.archiveTask(this, task.id, true);
                                            renderAll();
                                            showToast("Tarefa e passos concluídos.", "Desfazer", () -> {
                                                store.restoreSnapshot(this, beforeArchive);
                                                renderAll();
                                            });
                                        });
                                    } else {
                                        v.animate().translationX(UiHelper.dp(this, 260)).alpha(0f).setDuration(170).withEndAction(() -> {
                                            if (isTrash) {
                                                store.restoreTask(this, task.id);
                                                showToast("Tarefa restaurada.", null, null);
                                            } else if (task.completed) {
                                                store.toggleComplete(this, task.id, false);
                                                showToast("Tarefa reaberta.", "Desfazer", () -> {
                                                    store.restoreSnapshot(this, beforeArchive);
                                                    renderAll();
                                                });
                                            } else if (task.recurrence != null && task.recurrence.type != null && !task.recurrence.type.isEmpty()) {
                                                store.toggleComplete(this, task.id, false);
                                                TaskItem updated = store.getTaskById(task.id);
                                                String msg = updated != null
                                                    ? "Próxima ocorrência: " + DateUtils.formatDateLabel(updated.dueDate, updated.dueTime)
                                                    : "Avançada para próxima ocorrência";
                                                showToast(msg, "Desfazer", () -> {
                                                    store.restoreSnapshot(this, beforeArchive);
                                                    renderAll();
                                                });
                                            } else {
                                                store.archiveTask(this, task.id, false);
                                                showToast("Tarefa concluída.", "Desfazer", () -> {
                                                    store.restoreSnapshot(this, beforeArchive);
                                                    renderAll();
                                                });
                                            }
                                            renderAll();
                                        }).start();
                                    }
                                } else if (tx <= -threshold) {
                                    v.animate().translationX(-UiHelper.dp(this, 260)).alpha(0f).setDuration(170).withEndAction(() -> {
                                        if (isTrash) {
                                            store.permanentlyDeleteTask(this, task.id);
                                            showToast("Excluída definitivamente.", null, null);
                                        } else {
                                            store.softDeleteTask(this, task.id);
                                            showToast("Movida para a lixeira.", "Desfazer", () -> {
                                                store.restoreTask(this, task.id);
                                                renderAll();
                                            });
                                        }
                                        renderAll();
                                    }).start();
                                } else {
                                    v.animate().translationX(0f).setDuration(180).setInterpolator(new OvershootInterpolator(1.2f))
                                        .withEndAction(() -> revealBg.setVisibility(View.INVISIBLE)).start();
                                }
                                dragging[0] = false;
                                return true;
                            }
                            return false;
                    }
                    return false;
                });
            }

            card.setOnClickListener(v -> {
                UiHelper.animatePress(v);
                openTaskDetail(task.id);
            });
            card.setLongClickable(true);
            card.setOnLongClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                showTaskContextMenu(moreBtn, task);
                return true;
            });
            card.setOnContextClickListener(v -> {
                showTaskContextMenu(moreBtn, task);
                return true;
            });

            container.addView(swipeHost, hostLp);
            return swipeHost;
        }

        private LinearLayout makeSmallBadge(String icon, String text, int bg, int fg, int bd, Runnable onClick) {
            LinearLayout b = new LinearLayout(this);
            b.setOrientation(LinearLayout.HORIZONTAL);
            b.setGravity(Gravity.CENTER_VERTICAL);
            b.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 3.5f), UiHelper.dp(this, 8), UiHelper.dp(this, 3.5f));
            int strokePx = bd != Color.TRANSPARENT ? UiHelper.dp(this, 1) : 0;
            b.setBackground(onClick != null
                ? UiHelper.makeRipple(bg, bd, strokePx, UiHelper.dp(this, 99), pal)
                : UiHelper.makeBox(bg, bd, strokePx, UiHelper.dp(this, 99)));
            if (icon != null) {
                VectorIconView ic = new VectorIconView(this, icon, fg);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(UiHelper.dp(this, 11.5f), UiHelper.dp(this, 11.5f));
                ilp.setMarginEnd(UiHelper.dp(this, 4));
                b.addView(ic, ilp);
            }
            TextView tv = new TextView(this);
            tv.setText(text);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            tv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            tv.setTextColor(fg);
            b.addView(tv);
            if (onClick != null) b.setOnClickListener(v -> onClick.run());
            return b;
        }

        private void showTaskContextMenu(View anchor, TaskItem task) {
            boolean isTrash = task.deletedAt != null;
            List<DropdownEntry> entries = new ArrayList<>();
            entries.add(new DropdownEntry("open", "Abrir detalhes", "edit", 0, false));
            if (!isTrash) {
                entries.add(new DropdownEntry("schedule", "Agendar", "calendar", pal.monoCyan, false));
                entries.add(new DropdownEntry("priority", "Prioridade", "flag", pal.priorityColor(task.priority), false));
                entries.add(new DropdownEntry("tags", "Tags", "tag", pal.monoPurple, false));
                entries.add(new DropdownEntry("steps", "Etapas", "listChecks", pal.monoCyan, false));
                entries.add(new DropdownEntry("archive", task.completed ? "Reabrir" : "Concluir", "archive", pal.monoGreen, false));
                entries.add(new DropdownEntry("trash", "Mover para lixeira", "trash", pal.monoRed, false));
            } else {
                entries.add(new DropdownEntry("restore", "Restaurar", "rotateCcw", pal.monoGreen, false));
                entries.add(new DropdownEntry("purge", "Excluir definitivamente", "trash", pal.monoRed, false));
            }

            ExpressiveDropdown.show(anchor, pal, entries, id -> {
                switch (id) {
                    case "open": openTaskDetail(task.id); break;
                    case "schedule":
                        ModalDialogs.showScheduleDialog(this, pal, task.dueDate, task.dueTime, task.recurrence, (d, t, r) -> {
                            task.dueDate = d; task.dueTime = t; task.recurrence = r;
                            store.updateTask(this, task);
                            renderAll();
                        });
                        break;
                    case "priority":
                        ModalDialogs.showPriorityDialog(this, pal, task.priority, p -> {
                            task.priority = p;
                            store.updateTask(this, task);
                            renderAll();
                        });
                        break;
                    case "tags":
                        ModalDialogs.showTagsDialog(this, pal, store, task.tags, sel -> {
                            task.tags = new ArrayList<>(sel);
                            store.updateTask(this, task);
                            renderAll();
                        });
                        break;
                    case "steps":
                        ModalDialogs.showStepsDialog(this, pal, task.steps, updated -> {
                            task.steps = new ArrayList<>(updated);
                            store.updateTask(this, task);
                            renderAll();
                        });
                        break;
                    case "archive":
                        requestCompleteOrReopenTask(task);
                        break;
                    case "trash":
                        store.softDeleteTask(this, task.id);
                        renderAll();
                        showToast("Movida para a lixeira.", "Desfazer", () -> {
                            store.restoreTask(this, task.id);
                            renderAll();
                        });
                        break;
                    case "restore":
                        store.restoreTask(this, task.id);
                        renderAll();
                        showToast("Tarefa restaurada.", null, null);
                        break;
                    case "purge":
                        store.permanentlyDeleteTask(this, task.id);
                        renderAll();
                        showToast("Excluída definitivamente.", null, null);
                        break;
                }
            });
        }

        private int countIncompleteSteps(TaskItem task) {
            if (task == null || task.steps == null) return 0;
            int count = 0;
            for (StepItem s : task.steps) {
                if (!s.completed) count++;
            }
            return count;
        }

        private void requestCompleteOrReopenTask(TaskItem task) {
            if (task == null) return;
            if (!task.completed) {
                int pendingSteps = countIncompleteSteps(task);
                if (pendingSteps > 0) {
                    ModalDialogs.showIncompleteStepsConfirmDialog(this, pal, pendingSteps, () -> {
                        TaskItem before = store.toggleComplete(this, task.id, true);
                        renderAll();
                        if (before != null) {
                            String msg = (task.recurrence != null && !before.completed)
                                ? "Avançada para próxima ocorrência"
                                : "Tarefa e passos concluídos";
                            showToast(msg, "Desfazer", () -> {
                                store.restoreSnapshot(this, before);
                                renderAll();
                            });
                        }
                    });
                    return;
                }
            }
            TaskItem before = store.toggleComplete(this, task.id, false);
            renderAll();
            if (before != null) {
                String msg = (task.recurrence != null && !before.completed)
                    ? "Avançada para próxima ocorrência"
                    : (!before.completed ? "Tarefa concluída" : "Tarefa reaberta");
                showToast(msg, "Desfazer", () -> {
                    store.restoreSnapshot(this, before);
                    renderAll();
                });
            }
        }

        private static final class PrioGroup {
            final String priority;
            final int count;
            PrioGroup(String priority, int count) {
                this.priority = priority;
                this.count = count;
            }
        }

        private int calPrioColor(String priority, boolean isSel, ThemePalette pal) {
            if (isSel) {
                if (!pal.isLight) {
                    if ("high".equals(priority)) return 0xFFB81B46;
                    if ("medium".equals(priority)) return 0xFF9E3F00;
                    return 0xFF24660B;
                } else {
                    if ("high".equals(priority)) return 0xFFFF6188;
                    if ("medium".equals(priority)) return 0xFFFC9867;
                    return 0xFFA9DC76;
                }
            }
            return pal.priorityColor(priority);
        }

        private View makePrioBadge(Context ctx, PrioGroup g, boolean isSel, ThemePalette pal) {
            LinearLayout b = new LinearLayout(ctx);
            b.setOrientation(LinearLayout.HORIZONTAL);
            b.setGravity(Gravity.CENTER_VERTICAL);

            View dot = new View(ctx);
            int dColor = calPrioColor(g.priority, isSel, pal);
            dot.setBackground(UiHelper.makeBox(dColor, Color.TRANSPARENT, 0, UiHelper.dp(ctx, 99)));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(UiHelper.dp(ctx, 4.5f), UiHelper.dp(ctx, 4.5f));
            dlp.setMarginEnd(UiHelper.dp(ctx, 2f));
            b.addView(dot, dlp);

            TextView cnt = new TextView(ctx);
            cnt.setText(String.valueOf(g.count));
            cnt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
            cnt.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            cnt.setTextColor(isSel ? pal.accentBtnFg : pal.textSecondary);
            b.addView(cnt);

            return b;
        }

        // ==================== CALENDAR VIEW ====================
        private void renderCalendarView() {
            ScrollView sv = new ScrollView(this);
            sv.setVerticalScrollBarEnabled(false);
            LinearLayout col = new MaxWidthLinearLayout(this, 680);
            col.setOrientation(LinearLayout.VERTICAL);
            int pad = UiHelper.dp(this, 14);
            col.setPadding(pad, pad, pad, UiHelper.dp(this, 24));
            sv.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
            contentHost.addView(sv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            List<DateUtils.CalendarDay> cells = DateUtils.getCalendarMonthDays(calYear, calMonth0);
            String rangeStart = cells.get(0).dateStr;
            String rangeEnd = cells.get(cells.size() - 1).dateStr;
            Map<String, List<TaskItem>> dateMap = store.getTasksDateMap(rangeStart, rangeEnd);

            // Calendar card
            LinearLayout calCard = new LinearLayout(this);
            calCard.setOrientation(LinearLayout.VERTICAL);
            calCard.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 14), UiHelper.dp(this, 14), UiHelper.dp(this, 14));
            calCard.setBackground(UiHelper.makeBox(pal.bgSurface, pal.borderSubtle, UiHelper.dp(this, 1), UiHelper.dp(this, 20)));

            LinearLayout nav = new LinearLayout(this);
            nav.setOrientation(LinearLayout.HORIZONTAL);
            nav.setGravity(Gravity.CENTER_VERTICAL);

            nav.addView(makeSmallNavBtn("chevronLeft", () -> {
                calMonth0--;
                if (calMonth0 < 0) { calMonth0 = 11; calYear--; }
                renderAll();
            }), new LinearLayout.LayoutParams(UiHelper.dp(this, 36), UiHelper.dp(this, 36)));

            TextView mTv = new TextView(this);
            mTv.setText(DateUtils.formatMonthYear(calYear, calMonth0));
            mTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
            mTv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            mTv.setTextColor(pal.textPrimary);
            mTv.setGravity(Gravity.CENTER);
            nav.addView(mTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            nav.addView(makeSmallNavBtn("chevronRight", () -> {
                calMonth0++;
                if (calMonth0 > 11) { calMonth0 = 0; calYear++; }
                renderAll();
            }), new LinearLayout.LayoutParams(UiHelper.dp(this, 36), UiHelper.dp(this, 36)));

            calCard.addView(nav);

            LinearLayout wdRow = new LinearLayout(this);
            wdRow.setOrientation(LinearLayout.HORIZONTAL);
            wdRow.setPadding(0, UiHelper.dp(this, 10), 0, UiHelper.dp(this, 4));
            for (String wd : DateUtils.WEEKDAY_NAMES_SHORT) {
                TextView tv = new TextView(this);
                tv.setText(wd);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                tv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                tv.setTextColor(pal.textMuted);
                tv.setGravity(Gravity.CENTER);
                wdRow.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            calCard.addView(wdRow);

            int rows = cells.size() / 7;
            for (int r = 0; r < rows; r++) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                for (int c = 0; c < 7; c++) {
                    DateUtils.CalendarDay day = cells.get(r * 7 + c);
                    boolean isSel = day.dateStr.equals(calSelectedDate);
                    DateUtils.HolidayInfo hInfo = DateUtils.getHolidayInfo(day.dateStr);
                    boolean isHol = hInfo != null;
                    List<TaskItem> dayTasks = dateMap.get(day.dateStr);

                    FrameLayout cellWrap = new FrameLayout(this);
                    LinearLayout cell = new LinearLayout(this);
                    cell.setOrientation(LinearLayout.VERTICAL);
                    cell.setGravity(Gravity.CENTER_HORIZONTAL);
                    cell.setPadding(UiHelper.dp(this, 2), UiHelper.dp(this, 5), UiHelper.dp(this, 2), UiHelper.dp(this, 4));
                    int bg = isSel ? pal.accentBtnBg : (day.isToday ? pal.monoYellowSoft : (isHol ? pal.monoPurpleSoft : Color.TRANSPARENT));
                    int bd = isSel ? Color.TRANSPARENT : (isHol ? pal.monoPurpleBorder : (day.isToday ? pal.monoYellowBorder : Color.TRANSPARENT));
                    cell.setBackground(UiHelper.makeRipple(bg, bd, bd != Color.TRANSPARENT ? UiHelper.dp(this, 1) : 0, UiHelper.dp(this, 14), pal));
                    if (isHol) cell.setContentDescription(hInfo.name + (hInfo.isNational ? " (Feriado nacional)" : " (Data comemorativa)"));

                    TextView num = new TextView(this);
                    num.setText(String.valueOf(day.dayNumber));
                    num.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                    num.setTypeface(Typeface.create(Typeface.DEFAULT, (isSel || day.isToday || isHol) ? Typeface.BOLD : Typeface.NORMAL));
                    num.setTextColor(isSel ? pal.accentBtnFg : (isHol ? pal.monoPurple : (day.isToday ? pal.monoYellow : (day.isCurrentMonth ? pal.textPrimary : pal.textDim))));
                    num.setGravity(Gravity.CENTER);
                    LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    nlp.bottomMargin = UiHelper.dp(this, 3);
                    cell.addView(num, nlp);

                    LinearLayout indContainer = new LinearLayout(this);
                    indContainer.setOrientation(LinearLayout.VERTICAL);
                    indContainer.setGravity(Gravity.CENTER);

                    if (dayTasks != null && !dayTasks.isEmpty()) {
                        if (dayTasks.size() <= 4) {
                            LinearLayout dots = new LinearLayout(this);
                            dots.setOrientation(LinearLayout.HORIZONTAL);
                            dots.setGravity(Gravity.CENTER);
                            for (int di = 0; di < dayTasks.size(); di++) {
                                View dot = new View(this);
                                int dColor = calPrioColor(dayTasks.get(di).priority, isSel, pal);
                                dot.setBackground(UiHelper.makeBox(dColor, Color.TRANSPARENT, 0, UiHelper.dp(this, 99)));
                                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(UiHelper.dp(this, 4.5f), UiHelper.dp(this, 4.5f));
                                dlp.setMargins(UiHelper.dp(this, 1.2f), 0, UiHelper.dp(this, 1.2f), 0);
                                dots.addView(dot, dlp);
                            }
                            indContainer.addView(dots);
                        } else {
                            int highCount = 0;
                            int medCount = 0;
                            int lowCount = 0;
                            for (TaskItem tk : dayTasks) {
                                if ("high".equals(tk.priority)) highCount++;
                                else if ("medium".equals(tk.priority)) medCount++;
                                else lowCount++;
                            }
                            List<PrioGroup> groups = new ArrayList<>();
                            if (highCount > 0) groups.add(new PrioGroup("high", highCount));
                            if (medCount > 0) groups.add(new PrioGroup("medium", medCount));
                            if (lowCount > 0) groups.add(new PrioGroup("low", lowCount));

                            if (groups.size() <= 2) {
                                LinearLayout pRow = new LinearLayout(this);
                                pRow.setOrientation(LinearLayout.HORIZONTAL);
                                pRow.setGravity(Gravity.CENTER);
                                for (int gi = 0; gi < groups.size(); gi++) {
                                    if (gi > 0) {
                                        View sep = new View(this);
                                        pRow.addView(sep, new LinearLayout.LayoutParams(UiHelper.dp(this, 3.5f), 1));
                                    }
                                    pRow.addView(makePrioBadge(this, groups.get(gi), isSel, pal));
                                }
                                indContainer.addView(pRow);
                            } else {
                                LinearLayout row1 = new LinearLayout(this);
                                row1.setOrientation(LinearLayout.HORIZONTAL);
                                row1.setGravity(Gravity.CENTER);
                                row1.addView(makePrioBadge(this, groups.get(0), isSel, pal));
                                View sep1 = new View(this);
                                row1.addView(sep1, new LinearLayout.LayoutParams(UiHelper.dp(this, 3.5f), 1));
                                row1.addView(makePrioBadge(this, groups.get(1), isSel, pal));
                                LinearLayout.LayoutParams r1lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                                r1lp.bottomMargin = UiHelper.dp(this, 1.5f);
                                indContainer.addView(row1, r1lp);

                                LinearLayout row2 = new LinearLayout(this);
                                row2.setOrientation(LinearLayout.HORIZONTAL);
                                row2.setGravity(Gravity.CENTER);
                                row2.addView(makePrioBadge(this, groups.get(2), isSel, pal));
                                indContainer.addView(row2);
                            }
                        }
                    } else {
                        View spacer = new View(this);
                        indContainer.addView(spacer, new LinearLayout.LayoutParams(UiHelper.dp(this, 4), UiHelper.dp(this, 7)));
                    }
                    cell.addView(indContainer, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

                    cell.setOnClickListener(v -> {
                        UiHelper.animatePress(v);
                        calSelectedDate = day.dateStr;
                        manualDueDate = day.dateStr;
                        renderAll();
                    });

                    cellWrap.addView(cell, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    if (isHol) {
                        View hDot = new View(this);
                        hDot.setBackground(UiHelper.makeBox(isSel ? pal.accentBtnFg : pal.monoPurple, Color.TRANSPARENT, 0, UiHelper.dp(this, 99)));
                        FrameLayout.LayoutParams hdlp = new FrameLayout.LayoutParams(UiHelper.dp(this, 5), UiHelper.dp(this, 5), Gravity.TOP | Gravity.END);
                        hdlp.setMargins(0, UiHelper.dp(this, 5), UiHelper.dp(this, 5), 0);
                        cellWrap.addView(hDot, hdlp);
                    }

                    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, UiHelper.dp(this, 58), 1f);
                    clp.setMargins(UiHelper.dp(this, 2), UiHelper.dp(this, 2), UiHelper.dp(this, 2), UiHelper.dp(this, 2));
                    row.addView(cellWrap, clp);
                }
                calCard.addView(row);
            }

            List<DateUtils.HolidayInfo> monthHols = DateUtils.getHolidaysInMonth(calYear, calMonth0);
            if (!monthHols.isEmpty()) {
                View hDiv = new View(this);
                hDiv.setBackgroundColor(pal.borderSubtle);
                LinearLayout.LayoutParams hdl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 1));
                hdl.setMargins(0, UiHelper.dp(this, 10), 0, UiHelper.dp(this, 10));
                calCard.addView(hDiv, hdl);

                FlowLayout hList = new FlowLayout(this, 6, 6);
                for (DateUtils.HolidayInfo hi : monthHols) {
                    LinearLayout pill = UiHelper.makeChipButton(this, pal, "sparkles",
                        DateUtils.formatShortDate(hi.dateStr) + " · " + hi.name,
                        pal.monoPurpleSoft, pal.monoPurple, pal.monoPurpleBorder, () -> {
                            calSelectedDate = hi.dateStr;
                            manualDueDate = hi.dateStr;
                            renderAll();
                        });
                    hList.addView(pill);
                }
                calCard.addView(hList);
            }

            LinearLayout.LayoutParams cclp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cclp.bottomMargin = UiHelper.dp(this, 14);
            col.addView(calCard, cclp);

            // Day Panel Header with balanced right-aligned "Hoje" shortcut
            LinearLayout dayHdrRow = new LinearLayout(this);
            dayHdrRow.setOrientation(LinearLayout.HORIZONTAL);
            dayHdrRow.setGravity(Gravity.CENTER_VERTICAL);
            dayHdrRow.setPadding(UiHelper.dp(this, 4), 0, UiHelper.dp(this, 2), UiHelper.dp(this, 10));

            String selLabel = DateUtils.formatDateFull(calSelectedDate);
            TextView dayHdr = new TextView(this);
            dayHdr.setText(selLabel);
            dayHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
            dayHdr.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            dayHdr.setTextColor(pal.textPrimary);
            dayHdrRow.addView(dayHdr, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            String todayStr = DateUtils.todayStr();
            if (!todayStr.equals(calSelectedDate)) {
                LinearLayout todayChip = UiHelper.makeChipButton(this, pal, "sun", "Ir para hoje",
                    pal.monoYellowSoft, pal.monoYellow, Color.TRANSPARENT, () -> {
                        Calendar n = Calendar.getInstance();
                        calYear = n.get(Calendar.YEAR);
                        calMonth0 = n.get(Calendar.MONTH);
                        calSelectedDate = DateUtils.toDateStr(n);
                        manualDueDate = calSelectedDate;
                        renderAll();
                    });
                dayHdrRow.addView(todayChip);
            }
            col.addView(dayHdrRow);

            DateUtils.HolidayInfo selHol = DateUtils.getHolidayInfo(calSelectedDate);
            if (selHol != null) {
                LinearLayout banner = new LinearLayout(this);
                banner.setOrientation(LinearLayout.HORIZONTAL);
                banner.setGravity(Gravity.CENTER_VERTICAL);
                banner.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 9), UiHelper.dp(this, 12), UiHelper.dp(this, 9));
                banner.setBackground(UiHelper.makeBox(pal.monoPurpleSoft, pal.monoPurpleBorder, UiHelper.dp(this, 1), UiHelper.dp(this, 12)));
                banner.addView(new VectorIconView(this, "sparkles", pal.monoPurple),
                    new LinearLayout.LayoutParams(UiHelper.dp(this, 15), UiHelper.dp(this, 15)));
                TextView bt = new TextView(this);
                bt.setText(selHol.name + (selHol.isNational ? " · Feriado nacional" : " · Data comemorativa"));
                bt.setTextColor(pal.monoPurple);
                bt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                bt.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                LinearLayout.LayoutParams btlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                btlp.setMarginStart(UiHelper.dp(this, 8));
                banner.addView(bt, btlp);
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                blp.bottomMargin = UiHelper.dp(this, 10);
                col.addView(banner, blp);
            }

            List<TaskItem> dayTasks = dateMap.get(calSelectedDate);
            if (dayTasks == null || dayTasks.isEmpty()) {
                col.addView(makeEmptyState("calendar", "Dia livre", "Adicione uma tarefa abaixo para agendar para " + DateUtils.formatShortDate(calSelectedDate) + "."));
            } else {
                for (TaskItem tk : dayTasks) {
                    addTaskCardToContainer(col, tk, !tk.isProjectedOccurrence);
                }
            }
        }

        private FrameLayout makeSmallNavBtn(String icon, Runnable onClick) {
            FrameLayout fl = new FrameLayout(this);
            fl.setBackground(UiHelper.makeRipple(pal.bgInput, pal.borderSubtle, UiHelper.dp(this, 1), UiHelper.dp(this, 12), pal));
            fl.addView(new VectorIconView(this, icon, pal.textPrimary),
                new FrameLayout.LayoutParams(UiHelper.dp(this, 18), UiHelper.dp(this, 18), Gravity.CENTER));
            fl.setOnClickListener(v -> {
                UiHelper.animatePress(v);
                onClick.run();
            });
            return fl;
        }

        // ==================== SETTINGS VIEW ====================
        private void renderSettingsView() {
            ScrollView sv = new ScrollView(this);
            sv.setVerticalScrollBarEnabled(false);
            LinearLayout col = new MaxWidthLinearLayout(this, 680);
            col.setOrientation(LinearLayout.VERTICAL);
            int pad = UiHelper.dp(this, 16);
            col.setPadding(pad, pad, pad, UiHelper.dp(this, 28));
            sv.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
            contentHost.addView(sv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            // 1. Aparência
            ThemeMeta activeMeta = ThemePalette.getMeta(store.themeName);
            String effMode = ThemePalette.resolveEffectiveMode(store.themeMode, activeMeta.id);
            boolean canAuto = activeMeta.supportsLight && activeMeta.supportsDark;
            String themeDesc = canAuto
                ? "Tema " + activeMeta.label + " sincronizado com o sistema ou fixo."
                : (activeMeta.supportsLight
                    ? "Tema " + activeMeta.label + " disponível apenas no modo claro."
                    : "Tema " + activeMeta.label + " disponível apenas no modo escuro.");
            LinearLayout themeCard = makeSettingsCard("APARÊNCIA", themeDesc);
            LinearLayout themeSeg = new LinearLayout(this);
            themeSeg.setOrientation(LinearLayout.HORIZONTAL);
            String[][] themes = {
                {"auto", "Automático", "monitor"},
                {"light", "Claro", "sun"},
                {"dark", "Escuro", "moon"}
            };
            boolean[] modeEnabled = { canAuto, activeMeta.supportsLight, activeMeta.supportsDark };
            for (int i = 0; i < themes.length; i++) {
                String mode = themes[i][0];
                String lbl = themes[i][1];
                String ic = themes[i][2];
                boolean enabled = modeEnabled[i];
                boolean active = enabled && mode.equals(effMode);
                int fg = active ? pal.accentBtnFg : pal.textSecondary;
                LinearLayout tile = new LinearLayout(this);
                tile.setOrientation(LinearLayout.VERTICAL);
                tile.setGravity(Gravity.CENTER);
                tile.setPadding(UiHelper.dp(this, 6), UiHelper.dp(this, 12), UiHelper.dp(this, 6), UiHelper.dp(this, 12));
                tile.setBackground(enabled
                    ? UiHelper.makeRipple(
                        active ? pal.accentBtnBg : pal.bgInput,
                        active ? Color.TRANSPARENT : pal.borderSubtle,
                        active ? 0 : UiHelper.dp(this, 1),
                        UiHelper.dp(this, 16), pal)
                    : UiHelper.makeBox(pal.bgInput, pal.borderSubtle, UiHelper.dp(this, 1), UiHelper.dp(this, 16)));
                tile.setEnabled(enabled);
                tile.setClickable(enabled);
                tile.setFocusable(enabled);
                tile.setAlpha(enabled ? 1f : 0.36f);

                VectorIconView iconView = new VectorIconView(this, ic, fg);
                LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(UiHelper.dp(this, 18), UiHelper.dp(this, 18));
                ivLp.gravity = Gravity.CENTER_HORIZONTAL;
                ivLp.bottomMargin = UiHelper.dp(this, 6);
                tile.addView(iconView, ivLp);

                TextView lTv = new TextView(this);
                lTv.setText(lbl);
                lTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                lTv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                lTv.setTextColor(fg);
                lTv.setGravity(Gravity.CENTER);
                lTv.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
                lTv.setMaxLines(1);
                tile.addView(lTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                if (enabled) {
                    tile.setOnClickListener(v -> {
                        UiHelper.animatePress(v);
                        store.setThemeMode(this, mode);
                        refreshThemeAndRender();
                    });
                }

                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (i < themes.length - 1) plp.setMarginEnd(UiHelper.dp(this, 8));
                themeSeg.addView(tile, plp);
            }
            themeCard.addView(themeSeg);

            TextView palLbl = new TextView(this);
            palLbl.setText("TEMA");
            palLbl.setTextColor(pal.textMuted);
            palLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            palLbl.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            palLbl.setLetterSpacing(0.08f);
            LinearLayout.LayoutParams palLblLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            palLblLp.topMargin = UiHelper.dp(this, 14);
            palLblLp.bottomMargin = UiHelper.dp(this, 8);
            themeCard.addView(palLbl, palLblLp);

            int cols = 3;
            for (int r = 0; r < ThemePalette.THEMES.length; r += cols) {
                LinearLayout pRow = new LinearLayout(this);
                pRow.setOrientation(LinearLayout.HORIZONTAL);
                for (int c = 0; c < cols; c++) {
                    int idx = r + c;
                    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    if (c < cols - 1) clp.setMarginEnd(UiHelper.dp(this, 8));
                    if (idx >= ThemePalette.THEMES.length) {
                        View spacer = new View(this);
                        pRow.addView(spacer, clp);
                        continue;
                    }
                    ThemeMeta opt = ThemePalette.THEMES[idx];
                    boolean pActive = activeMeta.id.equals(opt.id);
                    int pFg = pActive ? pal.accentBtnFg : pal.textSecondary;
                    LinearLayout pTile = new LinearLayout(this);
                    pTile.setOrientation(LinearLayout.VERTICAL);
                    pTile.setGravity(Gravity.CENTER);
                    pTile.setPadding(UiHelper.dp(this, 6), UiHelper.dp(this, 10), UiHelper.dp(this, 6), UiHelper.dp(this, 10));
                    pTile.setBackground(UiHelper.makeRipple(
                        pActive ? pal.accentBtnBg : pal.bgInput,
                        pActive ? Color.TRANSPARENT : pal.borderSubtle,
                        pActive ? 0 : UiHelper.dp(this, 1),
                        UiHelper.dp(this, 14), pal));
                    pTile.setClickable(true);
                    pTile.setFocusable(true);

                    LinearLayout swRow = new LinearLayout(this);
                    swRow.setOrientation(LinearLayout.HORIZONTAL);
                    swRow.setGravity(Gravity.CENTER);
                    for (int s = 0; s < opt.swatches.length; s++) {
                        View dot = new View(this);
                        GradientDrawable gd = new GradientDrawable();
                        gd.setShape(GradientDrawable.OVAL);
                        gd.setColor(opt.swatches[s]);
                        gd.setStroke(UiHelper.dp(this, 1), pActive ? 0x47000000 : 0x33FFFFFF);
                        dot.setBackground(gd);
                        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(UiHelper.dp(this, 11), UiHelper.dp(this, 11));
                        if (s < opt.swatches.length - 1) dlp.setMarginEnd(UiHelper.dp(this, 3));
                        swRow.addView(dot, dlp);
                    }
                    LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    swLp.bottomMargin = UiHelper.dp(this, 6);
                    pTile.addView(swRow, swLp);

                    TextView nmTv = new TextView(this);
                    nmTv.setText(opt.label);
                    nmTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                    nmTv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                    nmTv.setTextColor(pFg);
                    nmTv.setGravity(Gravity.CENTER);
                    nmTv.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
                    nmTv.setMaxLines(1);
                    nmTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    pTile.addView(nmTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                    pTile.setOnClickListener(v -> {
                        UiHelper.animatePress(v);
                        store.setThemeName(this, opt.id);
                        refreshThemeAndRender();
                    });
                    pRow.addView(pTile, clp);
                }
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (r + cols < ThemePalette.THEMES.length) rlp.bottomMargin = UiHelper.dp(this, 8);
                themeCard.addView(pRow, rlp);
            }
            addSettingsCardMargin(col, themeCard);

            // 2. Notificações
            LinearLayout notifCard = makeSettingsCard("NOTIFICAÇÕES", "Alertas pontuais no horário agendado e resumo de atrasos a cada 10 minutos.");
            LinearLayout nRow = new LinearLayout(this);
            nRow.setOrientation(LinearLayout.HORIZONTAL);
            nRow.setGravity(Gravity.CENTER_VERTICAL);
            TextView nLbl = new TextView(this);
            nLbl.setText("Lembretes ativos");
            nLbl.setTextColor(pal.textPrimary);
            nLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
            nLbl.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            nRow.addView(nLbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            ExpressiveSwitch sw = new ExpressiveSwitch(this, pal, store.notificationsEnabled && NotificationScheduler.hasNotificationPermission(this));
            sw.setOnClickListener(v -> {
                if (!sw.isChecked()) {
                    requestAndEnableNotifications();
                } else {
                    store.setNotificationsEnabled(this, false);
                    sw.setChecked(false, true);
                    showToast("Notificações desativadas.", null, null);
                }
            });
            nRow.addView(sw);
            notifCard.addView(nRow);
            addSettingsCardMargin(col, notifCard);

            // 3. Tags
            int tagCount;
            synchronized (DATA_LOCK) {
                tagCount = store.tags.size();
            }
            String tagsDesc = tagCount == 0
                ? "Nenhuma tag criada ainda. Crie, renomeie ou remova tags usadas nas suas tarefas."
                : tagCount + (tagCount == 1 ? " tag criada" : " tags criadas") + ". Crie, renomeie ou remova tags usadas nas suas tarefas.";
            LinearLayout tagsCard = makeSettingsCard("TAGS", tagsDesc);
            LinearLayout manageTagsBtn = UiHelper.makeChipButton(this, pal, "tag", "Gerenciar tags",
                pal.monoPurpleSoft, pal.monoPurple, pal.monoPurpleBorder, () -> {
                    activeCategory = "tags";
                    renderAll();
                });
            manageTagsBtn.setGravity(Gravity.CENTER);
            manageTagsBtn.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 11), UiHelper.dp(this, 16), UiHelper.dp(this, 11));
            tagsCard.addView(manageTagsBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addSettingsCardMargin(col, tagsCard);

            // 4. Backup na Nuvem & Portabilidade JSON v3
            LinearLayout dataCard = makeSettingsCard("BACKUP & PORTABILIDADE JSON (v3)",
                "Backup automático nativo do Android ativo (Auto Backup + BackupManager). Exporte ou restaure arquivos .json sem permissões extras.");

            LinearLayout cloudRow = new LinearLayout(this);
            cloudRow.setOrientation(LinearLayout.HORIZONTAL);
            cloudRow.setGravity(Gravity.CENTER_VERTICAL);
            cloudRow.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 10));
            cloudRow.setBackground(UiHelper.makeBox(pal.monoGreenSoft, pal.monoGreenBorder, UiHelper.dp(this, 1), UiHelper.dp(this, 14)));
            VectorIconView cloudIc = new VectorIconView(this, "cloud", pal.monoGreen);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(UiHelper.dp(this, 18), UiHelper.dp(this, 18));
            clp.setMarginEnd(UiHelper.dp(this, 10));
            cloudRow.addView(cloudIc, clp);
            TextView cloudTv = new TextView(this);
            cloudTv.setText("Sincronização Android Cloud Backup ativada");
            cloudTv.setTextColor(pal.monoGreen);
            cloudTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            cloudTv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            cloudRow.addView(cloudTv);
            LinearLayout.LayoutParams crlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            crlp.bottomMargin = UiHelper.dp(this, 12);
            dataCard.addView(cloudRow, crlp);

            LinearLayout jsonBtn = UiHelper.makeChipButton(this, pal, "download", "Exportar / Importar JSON",
                pal.accentBtnBg, pal.accentBtnFg, Color.TRANSPARENT, () -> openDataTransferModal());
            jsonBtn.setGravity(Gravity.CENTER);
            jsonBtn.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 11), UiHelper.dp(this, 16), UiHelper.dp(this, 11));
            dataCard.addView(jsonBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addSettingsCardMargin(col, dataCard);

            // 5. Ajuda & Sobre
            LinearLayout aboutCard = makeSettingsCard("SOBRE E GUIA", "App de tarefas com linguagem natural · Versão 4.3.0");
            LinearLayout guideBtn = UiHelper.makeChipButton(this, pal, "sparkles", "Abrir guia rápido",
                pal.bgInput, pal.textPrimary, pal.borderSubtle, () -> ModalDialogs.showWelcomeDialog(this, pal, null));
            guideBtn.setGravity(Gravity.CENTER);
            guideBtn.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 10), UiHelper.dp(this, 16), UiHelper.dp(this, 10));
            LinearLayout.LayoutParams gblp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            gblp.bottomMargin = UiHelper.dp(this, 10);
            aboutCard.addView(guideBtn, gblp);

            LinearLayout changelogBtn = UiHelper.makeChipButton(this, pal, "fileText", "Ver changelog",
                pal.bgInput, pal.textPrimary, pal.borderSubtle, () -> {
                    activeCategory = "changelog";
                    renderAll();
                });
            changelogBtn.setGravity(Gravity.CENTER);
            changelogBtn.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 10), UiHelper.dp(this, 16), UiHelper.dp(this, 10));
            LinearLayout.LayoutParams chlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chlp.bottomMargin = UiHelper.dp(this, 10);
            aboutCard.addView(changelogBtn, chlp);

            LinearLayout clearBtn = UiHelper.makeChipButton(this, pal, "trash", "Apagar todos os dados",
                pal.monoRedSoft, pal.monoRed, pal.monoRedBorder, () -> {
                    ModalDialogs.showConfirmDialog(this, pal, "Apagar todos os dados",
                        "Isso removerá permanentemente todas as tarefas e tags locais. Deseja continuar?",
                        "Apagar tudo", true, () -> {
                            synchronized (DATA_LOCK) {
                                store.tasks.clear();
                                store.tags.clear();
                            }
                            store.saveData(this);
                            renderAll();
                            showToast("Todos os dados foram apagados.", null, null);
                        });
                });
            clearBtn.setGravity(Gravity.CENTER);
            clearBtn.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 10), UiHelper.dp(this, 16), UiHelper.dp(this, 10));
            aboutCard.addView(clearBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addSettingsCardMargin(col, aboutCard);
        }

        private static final String CHANGELOG_MD =
            "# Changelog\n\n"
            + "## 4.3.0 - 2027-01-02 - 05:54: 3 mudanças\n"
            + "- Adicionado seletor de tema em **Configurações → Aparência** com 9 paletas completas (Android e Web)\n"
            + "  - Temas com claro e escuro: **Monokai Pro** (padrão), **Tokyo Night**, **Modus**, **Everforest** e **Gruvbox**\n"
            + "  - Temas apenas escuros: **Nord Theme**, **Srcery** e **Gotham**\n"
            + "  - Tema apenas claro: **Sakura**\n"
            + "- Botões de modo (**Automático**, **Claro** e **Escuro**) agora são desativados automaticamente conforme a disponibilidade do tema selecionado\n"
            + "- Atualização sincronizada da versão para `4.3.0`\n\n"
            + "## 4.2.0 - 2027-01-02 - 05:48: 3 mudanças\n"
            + "- Expressões de agendamento agora permanecem no título da tarefa e são atualizadas automaticamente com o passar do tempo em Android e Web\n"
            + "  - Exemplos por dias: `daqui 5 dias` → `daqui 3 dias` → `amanhã` → `hoje` → `ontem` → `há X dias`\n"
            + "  - Exemplos por horas/minutos: `daqui 3 horas` → `daqui 1 hora` → `daqui 30 minutos` → `agora` → `há X min`\n"
            + "  - Atualização ao vivo a cada 30 segundos em títulos visíveis, além de widgets, notificações e alertas de conflito\n"
            + "- Ampliação das variantes de frases em linguagem natural (Android e Web)\n"
            + "  - Novos offsets e números por extenso (`daqui 5 dias`, `em 20 dias`, `dentro de 2 horas`, `daqui meia hora`, `daqui uma hora e meia`, `daqui a pouco`, `logo mais`, `mais tarde`, `quinzena`, `bimestre`, `trimestre`, `semestre`)\n"
            + "  - Novos atalhos de data/hora (`esta noite`, `hoje cedo`, `amanhã cedo`, `próxima semana`, `meio da semana/mês/ano`, `último/primeiro dia do mês/ano`, `DD-MM-YYYY`, `YYYY-MM-DD`, `às 10 e meia`, `meio-dia e meia`, `no almoço`, `fim da tarde`)\n"
            + "  - Novas recorrências e exceções (`dia sim dia não`, `semana sim semana não`, `de N em N dias`, `de segunda a sábado`, `todo fds`, `dia X de todo mês`, `com exceção de`, `a não ser`, `festa junina`, `7 de setembro`)\n"
            + "- Atualização sincronizada da versão para `4.2.0`\n\n"
            + "## 4.1.0 - 2027-01-02 - 04:59: 4 mudanças\n"
            + "- Tarefas recorrentes atrasadas agora coexistem com a ocorrência prevista de hoje em Hoje, Agendadas, Widgets e Calendário\n"
            + "  - Correção no avanço de recorrência Web (`nextOccurrenceDate`) para não pular o dia de hoje ao concluir uma tarefa atrasada\n"
            + "  - Correção na exibição Web para não marcar ocorrências previstas como atrasadas\n"
            + "  - Correção no calendário Android para projetar ocorrências de tarefas atrasadas há mais de 120 dias\n"
            + "- Aba **Arquivadas** e botões/ações de arquivar renomeados para **Concluídas** / **Concluir** (seção renomeada para **HISTÓRICO**)\n"
            + "  - Correção no gesto de deslizar para a direita no Android em tarefas concluídas para reabrir corretamente\n"
            + "- Destaque em roxo estendido a todos os 18 feriados e datas comemorativas reconhecidos pelo app (`Quarta-feira de Cinzas`, `São João`, `Véspera de Natal` e `Réveillon` adicionados ao calendário e seletor de datas)\n"
            + "  - Correção em `isHoliday` na Web para alinhar com o Android e pular apenas feriados nacionais em recorrências (5 bugs corrigidos)\n"
            + "- Atualização sincronizada da versão para `4.1.0`\n\n"
            + "## 4.0.2 - 2026-12-30 - 12:32: 3 mudanças\n"
            + "- Workflow atualizado para exigir e assinar o APK Release com a keystore em Base64 dos secrets do repositório\n"
            + "- Suporte no `Makefile` para `STORE_PASS` e passagem segura de senha ao `apksigner` via variáveis de ambiente\n"
            + "- Atualização sincronizada da versão para `4.0.2`\n\n"
            + "## 4.0.1 - 2026-12-30 - 10:47: 3 mudanças\n"
            + "- Notificações de tarefas atrasadas passaram a ser enviadas a cada 10 minutos em Android e Web\n"
            + "- Correção no reagendamento de alarmes no Android para preservar o intervalo após edições e cobrir tarefas que vencem com o app fechado (1 bug corrigido)\n"
            + "- Atualização sincronizada da versão para `4.0.1`\n\n"
            + "## 4.0.0 - 2026-12-30 - 05:25: 3 mudanças\n"
            + "- Suporte a feriados nacionais do Brasil e exceções em agendamentos e linguagem natural\n"
            + "  - Reconhecimento de datas festivas (ex.: `no reveillon`, `no natal`, `na páscoa`, `no carnaval`, `em tiradentes`)\n"
            + "  - Exceções em recorrências via texto (`menos nos feriados`, `exceto natal`, `exceto sexta`, `menos dia 25/12`) e pelo modal de agendamento\n"
            + "  - Correção do suporte a dias abreviados (`seg`, `qua`, `sex`) no parser Android\n"
            + "- Destaque visual em roxo para feriados no calendário, lista de feriados do mês e banner no painel do dia\n"
            + "- Atualização sincronizada da versão para `4.0.0`\n\n"
            + "## 3.1.0 - 2026-12-29 - 08:11: 2 mudanças\n"
            + "- Aumento do tamanho dos dias no calendário para exibir mais indicadores de tarefas\n"
            + "  - Células ampliadas para 58px/dp com espaçamento balanceado\n"
            + "  - Indicadores individuais por prioridade (alta, média e baixa) para até 4 tarefas\n"
            + "  - Indicadores agrupados com contagem numérica por tipo de prioridade quando houver mais tarefas do que o limite visual\n"
            + "- Atualização sincronizada da versão para `3.1.0`\n\n"
            + "## 3.0.0 - 2026-12-29 - 07:56: 2 mudanças\n"
            + "- Widgets nativos para a tela inicial do Android\n"
            + "  - Widget **Tarefas · Hoje** com progresso diário, contagem e criação rápida\n"
            + "  - Widget **Tarefas · Agendadas** com próximas tarefas, datas e atrasos\n"
            + "  - Conclusão direta pelo widget e abertura instantânea da tarefa no app\n"
            + "- Atualização sincronizada da versão para `3.0.0`\n\n"
            + "## 2.1.1 - 2026-12-28 - 09:03: 2 mudanças\n"
            + "- Atualização do formato dos títulos no `CHANGELOG.md` para `VERSÃO - ANO-MES-DIA - HORA: N mudanças`\n"
            + "- Atualização sincronizada da versão para `2.1.1`\n\n"
            + "## 2.1.0 - 2026-12-28 - 08:51: 3 mudanças\n"
            + "- Criação do `CHANGELOG.md` com o histórico completo do app\n"
            + "- Acesso ao changelog dentro do app com formatação Markdown preservada\n"
            + "  - Nova página **Changelog** acessível em Configurações\n"
            + "  - Suporte a títulos, listas, sub-itens, negrito e código em Web e Android\n"
            + "- Atualização sincronizada da versão para `2.1.0`\n\n"
            + "## 2.0.0 - 2026-12-28 - 08:06: 2 mudanças\n"
            + "- Nova página **Gerenciar tags** acessível por Configurações\n"
            + "  - Criação, renomeação com validação e exclusão de tags\n"
            + "  - Exibição da contagem de tarefas associadas por tag\n"
            + "- Atualização sincronizada da versão para `2.0.0`\n\n"
            + "## 1.3.0 - 2026-12-28 - 08:02: 2 mudanças\n"
            + "- Barra lateral mantida sempre visível em telas maiores (`>= 720px/dp`)\n"
            + "  - Telas de busca e detalhes exibidas dentro do painel principal\n"
            + "  - Troca de visão pela barra lateral salva e fecha telas sobrepostas\n"
            + "- Atualização sincronizada da versão para `1.3.0`\n\n"
            + "## 1.2.1 - 2026-12-28 - 07:29: 2 mudanças\n"
            + "- Logo do app adicionada como favicon SVG no `index.html`\n"
            + "- Atualização sincronizada da versão para `1.2.1`\n\n"
            + "## 1.2.0 - 2026-12-28 - 07:19: 3 mudanças\n"
            + "- Abertura do menu da tarefa ao clicar com botão direito ou tocar e segurar\n"
            + "- Largura reduzida e centralizada (`680px/dp`) nas telas de busca e detalhes\n"
            + "- Atualização sincronizada da versão para `1.2.0`\n\n"
            + "## 1.1.2 - 2026-12-28 - 07:10: 2 mudanças\n"
            + "- Reorganização da barra lateral em telas maiores\n"
            + "  - Ocultação dos subtítulos de seção (`VISÕES` e `ARQUIVO`)\n"
            + "  - Centralização vertical dos botões de visões\n"
            + "  - Reposicionamento de Arquivadas, Lixeira e Progresso de hoje\n"
            + "- Sincronização garantida entre Web e Android (`v1.1.2`)\n\n"
            + "## 1.1.1 - 2026-12-28 - 06:55: 2 mudanças\n"
            + "- Largura reduzida e centralizada (`680px/dp`) no conteúdo e compositor em telas maiores\n"
            + "- Correção do cursor sobrepondo letras com sintaxe natural no `index.html`\n\n"
            + "## 1.1.0 - 2026-12-28 - 06:40: 1 mudança\n"
            + "- Criação da réplica web em arquivo único `index.html` com armazenamento no IndexedDB\n\n"
            + "## 1.0.1 - 2026-12-28 - 06:15: 3 mudanças\n"
            + "- Confirmação ao concluir tarefa com passos pendentes\n"
            + "  - Opção para cancelar ou concluir tarefa e passos juntos\n"
            + "- Texto centralizado no seletor de aparência em Configurações\n"
            + "- Maior espaçamento entre botões no campo de entrada de tarefas\n\n"
            + "## 1.0.0 - 2026-12-28 - 05:42: 6 mudanças\n"
            + "- Lançamento do app Android em Java puro com tema Monokai Pro (claro, escuro e automático)\n"
            + "- Entrada de tarefas com linguagem natural\n"
            + "  - Reconhecimento de datas, horários, recorrência, prioridades (`:1`, `:2`, `:3`) e `#tags`\n"
            + "  - Detecção de conflitos de horário e rascunhos\n"
            + "- Visões Hoje, Agendadas, Calendário, Rascunhos, Recorrentes, Arquivadas e Lixeira (30 dias)\n"
            + "- Cartões com deslize horizontal, etapas expansíveis e tela de edição\n"
            + "- Busca global por texto, tags, prioridade e status\n"
            + "- Exportação/importação JSON (v3), notificações locais e layout para tablets";

        private CharSequence formatInlineMarkdown(String text) {
            SpannableStringBuilder sb = new SpannableStringBuilder();
            int i = 0;
            int n = text.length();
            while (i < n) {
                if (i + 1 < n && text.charAt(i) == '*' && text.charAt(i + 1) == '*') {
                    int end = text.indexOf("**", i + 2);
                    if (end > i + 2) {
                        int s = sb.length();
                        sb.append(text.substring(i + 2, end));
                        int e = sb.length();
                        sb.setSpan(new StyleSpan(Typeface.BOLD), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        sb.setSpan(new ForegroundColorSpan(pal.textPrimary), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        i = end + 2;
                        continue;
                    }
                }
                if (text.charAt(i) == '`') {
                    int end = text.indexOf('`', i + 1);
                    if (end > i + 1) {
                        int s = sb.length();
                        sb.append(" " + text.substring(i + 1, end) + " ");
                        int e = sb.length();
                        sb.setSpan(new TypefaceSpan("monospace"), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        sb.setSpan(new BackgroundColorSpan(pal.bgInput), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        sb.setSpan(new ForegroundColorSpan(pal.monoYellow), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        i = end + 1;
                        continue;
                    }
                }
                sb.append(text.charAt(i));
                i++;
            }
            return sb;
        }

        private void renderChangelogView() {
            ScrollView sv = new ScrollView(this);
            sv.setVerticalScrollBarEnabled(false);
            LinearLayout col = new MaxWidthLinearLayout(this, 680);
            col.setOrientation(LinearLayout.VERTICAL);
            int pad = UiHelper.dp(this, 16);
            col.setPadding(pad, pad, pad, UiHelper.dp(this, 28));
            sv.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
            contentHost.addView(sv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            LinearLayout currentCard = null;
            LinearLayout currentList = null;

            String[] lines = CHANGELOG_MD.split("\n");
            for (String rawLine : lines) {
                String trimmed = rawLine.trim();
                if (trimmed.isEmpty()) continue;

                if (trimmed.startsWith("# ")) {
                    LinearLayout hdrRow = new LinearLayout(this);
                    hdrRow.setOrientation(LinearLayout.HORIZONTAL);
                    hdrRow.setGravity(Gravity.CENTER_VERTICAL);
                    hdrRow.setPadding(UiHelper.dp(this, 2), 0, UiHelper.dp(this, 2), UiHelper.dp(this, 12));

                    TextView h1 = new TextView(this);
                    h1.setText(trimmed.substring(2).trim());
                    h1.setTextColor(pal.textPrimary);
                    h1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
                    h1.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                    hdrRow.addView(h1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    TextView verPill = new TextView(this);
                    String topVer = "v4.3.0";
                    for (String l : lines) {
                        if (l.trim().startsWith("## ")) {
                            String s = l.trim().substring(3).trim();
                            int dash = s.indexOf(" - ");
                            if (dash > 0) {
                                topVer = "v" + s.substring(0, dash).trim();
                            }
                            break;
                        }
                    }
                    verPill.setText(topVer);
                    verPill.setTextColor(pal.monoYellow);
                    verPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                    verPill.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                    verPill.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 4), UiHelper.dp(this, 10), UiHelper.dp(this, 4));
                    verPill.setBackground(UiHelper.makeBox(pal.monoYellowSoft, pal.monoYellowBorder, UiHelper.dp(this, 1), UiHelper.dp(this, 99)));
                    hdrRow.addView(verPill);

                    col.addView(hdrRow);
                    currentCard = null;
                    currentList = null;
                    continue;
                }

                if (trimmed.startsWith("## ")) {
                    currentCard = new LinearLayout(this);
                    currentCard.setOrientation(LinearLayout.VERTICAL);
                    currentCard.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 14), UiHelper.dp(this, 16), UiHelper.dp(this, 14));
                    currentCard.setBackground(UiHelper.makeBox(pal.bgSurface, pal.borderSubtle, UiHelper.dp(this, 1), UiHelper.dp(this, 20)));

                    TextView h2 = new TextView(this);
                    h2.setText(trimmed.substring(3).trim());
                    h2.setTextColor(pal.monoYellow);
                    h2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
                    h2.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                    LinearLayout.LayoutParams h2lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    h2lp.bottomMargin = UiHelper.dp(this, 8);
                    currentCard.addView(h2, h2lp);

                    View div = new View(this);
                    div.setBackgroundColor(pal.borderSubtle);
                    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 1));
                    dlp.bottomMargin = UiHelper.dp(this, 8);
                    currentCard.addView(div, dlp);

                    currentList = new LinearLayout(this);
                    currentList.setOrientation(LinearLayout.VERTICAL);
                    currentCard.addView(currentList);
                    addSettingsCardMargin(col, currentCard);
                    continue;
                }

                boolean isSub = rawLine.startsWith("  - ") || rawLine.startsWith("    - ");
                if (isSub || trimmed.startsWith("- ")) {
                    if (currentList == null) {
                        currentList = new LinearLayout(this);
                        currentList.setOrientation(LinearLayout.VERTICAL);
                        col.addView(currentList);
                    }
                    String itemText = trimmed.substring(2).trim();
                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.TOP);

                    TextView bullet = new TextView(this);
                    bullet.setText(isSub ? "◦" : "•");
                    bullet.setTextColor(isSub ? pal.textDim : pal.monoCyan);
                    bullet.setTextSize(TypedValue.COMPLEX_UNIT_SP, isSub ? 13f : 14f);
                    bullet.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                    LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    blp.setMarginEnd(UiHelper.dp(this, 8));
                    row.addView(bullet, blp);

                    TextView tv = new TextView(this);
                    tv.setText(formatInlineMarkdown(itemText));
                    tv.setTextColor(isSub ? pal.textMuted : pal.textSecondary);
                    tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isSub ? 12.8f : 13.5f);
                    tv.setLineSpacing(0f, 1.18f);
                    row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rlp.setMarginStart(isSub ? UiHelper.dp(this, 18) : 0);
                    rlp.topMargin = UiHelper.dp(this, isSub ? 4 : 6);
                    currentList.addView(row, rlp);
                }
            }
        }

        private void showRenameTagDialog(TagItem tag) {
            final Dialog[] holder = new Dialog[1];
            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);

            EditText input = new EditText(this);
            input.setText(tag.name);
            input.setSelection(tag.name.length());
            input.setHint("Nome da tag");
            input.setHintTextColor(pal.textDim);
            input.setTextColor(pal.textPrimary);
            input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            input.setSingleLine(true);
            input.setImeOptions(EditorInfo.IME_ACTION_DONE);
            input.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 11), UiHelper.dp(this, 14), UiHelper.dp(this, 11));
            input.setBackground(UiHelper.makeBox(pal.bgInput, pal.borderSubtle, UiHelper.dp(this, 1), UiHelper.dp(this, 14)));
            body.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            TextView errTv = new TextView(this);
            errTv.setTextColor(pal.monoRed);
            errTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            elp.topMargin = UiHelper.dp(this, 6);
            body.addView(errTv, elp);

            Runnable submitRename = () -> {
                String val = input.getText().toString().trim().replaceFirst("^#+", "");
                if (val.isEmpty()) {
                    errTv.setText("Digite um nome válido para a tag.");
                    return;
                }
                if (val.equals(tag.name)) {
                    holder[0].dismiss();
                    return;
                }
                int res = store.renameTag(this, tag.id, val);
                if (res == 0) {
                    errTv.setText("Já existe uma tag chamada #" + val + ".");
                    return;
                }
                if (res < 0) {
                    errTv.setText("Não foi possível renomear esta tag.");
                    return;
                }
                holder[0].dismiss();
                renderAll();
                showToast("Tag renomeada para #" + val + ".", null, null);
            };

            input.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_DONE || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                    submitRename.run();
                    return true;
                }
                return false;
            });

            LinearLayout footer = new LinearLayout(this);
            footer.setOrientation(LinearLayout.HORIZONTAL);
            footer.setGravity(Gravity.END);
            LinearLayout cancelBtn = UiHelper.makeChipButton(this, pal, null, "Cancelar",
                pal.bgInput, pal.textSecondary, pal.borderSubtle, () -> holder[0].dismiss());
            cancelBtn.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 10), UiHelper.dp(this, 16), UiHelper.dp(this, 10));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.setMarginEnd(UiHelper.dp(this, 8));
            footer.addView(cancelBtn, clp);

            LinearLayout okBtn = UiHelper.makeChipButton(this, pal, "check", "Salvar",
                pal.accentBtnBg, pal.accentBtnFg, Color.TRANSPARENT, submitRename);
            okBtn.setPadding(UiHelper.dp(this, 18), UiHelper.dp(this, 10), UiHelper.dp(this, 18), UiHelper.dp(this, 10));
            footer.addView(okBtn);

            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.topMargin = UiHelper.dp(this, 14);
            body.addView(footer, flp);

            holder[0] = ModalDialogs.createExpressiveDialog(this, pal, "Renomear tag", body, false);
            ModalDialogs.showSafely(this, holder[0]);
            input.requestFocus();
        }

        private void renderTagsManagerView() {
            ScrollView sv = new ScrollView(this);
            sv.setVerticalScrollBarEnabled(false);
            LinearLayout col = new MaxWidthLinearLayout(this, 680);
            col.setOrientation(LinearLayout.VERTICAL);
            int pad = UiHelper.dp(this, 16);
            col.setPadding(pad, pad, pad, UiHelper.dp(this, 28));
            sv.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
            contentHost.addView(sv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            // Create new tag card
            LinearLayout createCard = makeSettingsCard("NOVA TAG", "Adicione uma nova tag para organizar suas tarefas.");
            LinearLayout addRow = new LinearLayout(this);
            addRow.setOrientation(LinearLayout.HORIZONTAL);
            addRow.setGravity(Gravity.CENTER_VERTICAL);

            EditText input = new EditText(this);
            input.setHint("Nome da tag (ex: trabalho)");
            input.setHintTextColor(pal.textDim);
            input.setTextColor(pal.textPrimary);
            input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            input.setSingleLine(true);
            input.setImeOptions(EditorInfo.IME_ACTION_DONE);
            input.setPadding(UiHelper.dp(this, 13), UiHelper.dp(this, 10), UiHelper.dp(this, 13), UiHelper.dp(this, 10));
            input.setBackground(UiHelper.makeBox(pal.bgInput, pal.borderSubtle, UiHelper.dp(this, 1), UiHelper.dp(this, 14)));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            ilp.setMarginEnd(UiHelper.dp(this, 8));
            addRow.addView(input, ilp);

            Runnable handleCreate = () -> {
                String clean = input.getText().toString().trim().replaceFirst("^#+", "");
                if (clean.isEmpty()) return;
                String norm = normalizeText(clean);
                boolean exists = false;
                synchronized (DATA_LOCK) {
                    for (TagItem t : store.tags) {
                        if (normalizeText(t.name).equals(norm)) {
                            exists = true;
                            break;
                        }
                    }
                }
                if (exists) {
                    showToast("A tag #" + clean + " já existe.", null, null);
                    return;
                }
                TagItem created = store.ensureTag(this, clean);
                input.setText("");
                if (created != null) {
                    renderAll();
                    showToast("Tag #" + created.name + " criada!", null, null);
                }
            };

            input.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_DONE || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                    handleCreate.run();
                    return true;
                }
                return false;
            });

            LinearLayout addBtn = UiHelper.makeChipButton(this, pal, "plus", "Criar",
                pal.monoPurpleSoft, pal.monoPurple, pal.monoPurpleBorder, handleCreate);
            addBtn.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 10), UiHelper.dp(this, 14), UiHelper.dp(this, 10));
            addRow.addView(addBtn);
            createCard.addView(addRow);
            addSettingsCardMargin(col, createCard);

            List<TagItem> sorted;
            synchronized (DATA_LOCK) {
                sorted = new ArrayList<>(store.tags);
            }
            Collections.sort(sorted, (a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.name, b.name));

            TextView secLbl = new TextView(this);
            secLbl.setText("TAGS CRIADAS (" + sorted.size() + ")");
            secLbl.setTextColor(pal.textDim);
            secLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            secLbl.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            secLbl.setPadding(UiHelper.dp(this, 4), UiHelper.dp(this, 4), UiHelper.dp(this, 4), UiHelper.dp(this, 10));
            col.addView(secLbl);

            if (sorted.isEmpty()) {
                col.addView(makeEmptyState("tag", "Nenhuma tag criada ainda", "Crie uma tag acima ou use #tag ao adicionar tarefas."));
                return;
            }

            for (TagItem tg : sorted) {
                int count = store.getTagUsageCount(tg.id);
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 12), UiHelper.dp(this, 14), UiHelper.dp(this, 12));
                row.setBackground(UiHelper.makeBox(pal.bgSurface, pal.borderSubtle, UiHelper.dp(this, 1), UiHelper.dp(this, 16)));

                FrameLayout iconWrap = new FrameLayout(this);
                iconWrap.setBackground(UiHelper.makeBox(pal.monoPurpleSoft, pal.monoPurpleBorder, UiHelper.dp(this, 1), UiHelper.dp(this, 12)));
                iconWrap.addView(new VectorIconView(this, "tag", pal.monoPurple),
                    new FrameLayout.LayoutParams(UiHelper.dp(this, 17), UiHelper.dp(this, 17), Gravity.CENTER));
                LinearLayout.LayoutParams iwlp = new LinearLayout.LayoutParams(UiHelper.dp(this, 36), UiHelper.dp(this, 36));
                iwlp.setMarginEnd(UiHelper.dp(this, 12));
                row.addView(iconWrap, iwlp);

                LinearLayout info = new LinearLayout(this);
                info.setOrientation(LinearLayout.VERTICAL);
                TextView nameTv = new TextView(this);
                nameTv.setText("#" + tg.name);
                nameTv.setTextColor(pal.textPrimary);
                nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
                nameTv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                nameTv.setSingleLine(true);
                nameTv.setEllipsize(TextUtils.TruncateAt.END);
                info.addView(nameTv);

                TextView countTv = new TextView(this);
                countTv.setText(count == 1 ? "1 tarefa associada" : count + " tarefas associadas");
                countTv.setTextColor(pal.textMuted);
                countTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                LinearLayout.LayoutParams ctlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                ctlp.topMargin = UiHelper.dp(this, 2);
                info.addView(countTv, ctlp);
                row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                FrameLayout renameBtn = new FrameLayout(this);
                renameBtn.setBackground(UiHelper.makeRipple(pal.bgInput, pal.borderSubtle, UiHelper.dp(this, 1), UiHelper.dp(this, 12), pal));
                renameBtn.addView(new VectorIconView(this, "edit", pal.textSecondary),
                    new FrameLayout.LayoutParams(UiHelper.dp(this, 15), UiHelper.dp(this, 15), Gravity.CENTER));
                renameBtn.setOnClickListener(v -> showRenameTagDialog(tg));
                LinearLayout.LayoutParams rblp = new LinearLayout.LayoutParams(UiHelper.dp(this, 34), UiHelper.dp(this, 34));
                rblp.setMarginStart(UiHelper.dp(this, 8));
                rblp.setMarginEnd(UiHelper.dp(this, 6));
                row.addView(renameBtn, rblp);

                FrameLayout delBtn = new FrameLayout(this);
                delBtn.setBackground(UiHelper.makeRipple(pal.monoRedSoft, pal.monoRedBorder, UiHelper.dp(this, 1), UiHelper.dp(this, 12), pal));
                delBtn.addView(new VectorIconView(this, "trash", pal.monoRed),
                    new FrameLayout.LayoutParams(UiHelper.dp(this, 15), UiHelper.dp(this, 15), Gravity.CENTER));
                delBtn.setOnClickListener(v -> {
                    String msg = count > 0
                        ? "A tag #" + tg.name + " será removida de " + count + (count == 1 ? " tarefa." : " tarefas.")
                        : "Deseja excluir a tag #" + tg.name + "?";
                    ModalDialogs.showConfirmDialog(this, pal, "Excluir tag?", msg, "Excluir", true, () -> {
                        store.deleteTag(this, tg.id);
                        renderAll();
                        showToast("Tag #" + tg.name + " excluída.", null, null);
                    });
                });
                row.addView(delBtn, new LinearLayout.LayoutParams(UiHelper.dp(this, 34), UiHelper.dp(this, 34)));

                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = UiHelper.dp(this, 8);
                col.addView(row, rlp);
            }
        }

        private LinearLayout makeSettingsCard(String title, String desc) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 16), UiHelper.dp(this, 16), UiHelper.dp(this, 16));
            card.setBackground(UiHelper.makeBox(pal.bgSurface, pal.borderSubtle, UiHelper.dp(this, 1), UiHelper.dp(this, 20)));

            TextView t = new TextView(this);
            t.setText(title);
            t.setTextColor(pal.textMuted);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            t.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            card.addView(t);

            TextView d = new TextView(this);
            d.setText(desc);
            d.setTextColor(pal.textSecondary);
            d.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            d.setLineSpacing(UiHelper.dp(this, 2), 1f);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.topMargin = UiHelper.dp(this, 4);
            dlp.bottomMargin = UiHelper.dp(this, 12);
            card.addView(d, dlp);
            return card;
        }

        private void addSettingsCardMargin(LinearLayout parent, View card) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = UiHelper.dp(this, 12);
            parent.addView(card, lp);
        }

        // ==================== TASK DETAIL VIEW ====================
        private void openTaskDetail(String taskId) {
            TaskItem orig = store.getTaskById(taskId);
            if (orig == null) return;
            selectedTaskId = taskId;
            detailDraftModel = orig.copy();
            if (searchOpen) closeSearch();
            syncBackCallback();
            renderTaskDetailOverlay();
        }

        private void closeTaskDetail(boolean saveChanges) {
            if (saveChanges && detailDraftModel != null && selectedTaskId != null) {
                store.updateTask(this, detailDraftModel);
            }
            selectedTaskId = null;
            detailDraftModel = null;
            hideKeyboard();
            detailOverlay.animate().cancel();
            detailOverlay.animate().alpha(0f).setDuration(150).withEndAction(() -> {
                if (selectedTaskId == null) {
                    detailOverlay.setVisibility(View.GONE);
                    detailOverlay.removeAllViews();
                    renderAll();
                }
            }).start();
        }

        private void renderTaskDetailOverlay() {
            if (detailDraftModel == null) return;
            detailOverlay.animate().cancel();
            detailOverlay.removeAllViews();
            detailOverlay.setVisibility(View.VISIBLE);
            detailOverlay.setAlpha(1f);

            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);

            // Top bar
            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_HORIZONTAL);
            top.setBackgroundColor(pal.bgChrome);
            top.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 10));

            MaxWidthLinearLayout topInner = new MaxWidthLinearLayout(this, 680);
            topInner.setOrientation(LinearLayout.HORIZONTAL);
            topInner.setGravity(Gravity.CENTER_VERTICAL);

            FrameLayout back = makeHeaderIconBtn("arrowLeft", () -> closeTaskDetail(true));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(UiHelper.dp(this, 40), UiHelper.dp(this, 40));
            blp.setMarginEnd(UiHelper.dp(this, 10));
            topInner.addView(back, blp);

            TextView barTitle = new TextView(this);
            barTitle.setText(detailDraftModel.isDraft ? "Rascunho" : "Detalhes da tarefa");
            barTitle.setTextColor(pal.textPrimary);
            barTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            barTitle.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            topInner.addView(barTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            if (detailDraftModel.isDraft) {
                LinearLayout pubBtn = UiHelper.makeChipButton(this, pal, "check", "Publicar",
                    pal.accentBtnBg, pal.accentBtnFg, Color.TRANSPARENT, () -> {
                        detailDraftModel.isDraft = false;
                        closeTaskDetail(true);
                        showToast("Rascunho ativado!", null, null);
                    });
                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                plp.setMarginEnd(UiHelper.dp(this, 8));
                topInner.addView(pubBtn, plp);
            }

            FrameLayout delBtn = makeHeaderIconBtn("trash", () -> {
                String idToDel = detailDraftModel.id;
                boolean wasTrash = detailDraftModel.deletedAt != null;
                selectedTaskId = null;
                detailDraftModel = null;
                detailOverlay.setVisibility(View.GONE);
                if (wasTrash) {
                    store.permanentlyDeleteTask(this, idToDel);
                    showToast("Excluída definitivamente.", null, null);
                } else {
                    store.softDeleteTask(this, idToDel);
                    showToast("Movida para a lixeira.", "Desfazer", () -> {
                        store.restoreTask(this, idToDel);
                        renderAll();
                    });
                }
                renderAll();
            });
            topInner.addView(delBtn, new LinearLayout.LayoutParams(UiHelper.dp(this, 40), UiHelper.dp(this, 40)));
            top.addView(topInner, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            root.addView(top);

            View topDiv = new View(this);
            topDiv.setBackgroundColor(pal.borderSubtle);
            root.addView(topDiv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 1)));

            // Body scroll
            ScrollView sv = new ScrollView(this);
            sv.setVerticalScrollBarEnabled(false);
            MaxWidthLinearLayout body = new MaxWidthLinearLayout(this, 680);
            body.setOrientation(LinearLayout.VERTICAL);
            int pad = UiHelper.dp(this, 16);
            body.setPadding(pad, pad, pad, UiHelper.dp(this, 28));

            // Title input
            EditText titleEd = new EditText(this);
            titleEd.setText(detailDraftModel.title);
            titleEd.setHint("Título da tarefa");
            titleEd.setHintTextColor(pal.textDim);
            titleEd.setTextColor(pal.textPrimary);
            titleEd.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
            titleEd.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            titleEd.setBackground(UiHelper.makeBox(pal.bgInput, pal.borderSubtle, UiHelper.dp(this, 1), UiHelper.dp(this, 16)));
            titleEd.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 12), UiHelper.dp(this, 14), UiHelper.dp(this, 12));
            titleEd.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    if (detailDraftModel != null) detailDraftModel.title = s.toString().trim();
                }
            });
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.bottomMargin = UiHelper.dp(this, 12);
            body.addView(titleEd, tlp);

            // Details notes input
            EditText notesEd = new EditText(this);
            notesEd.setText(detailDraftModel.details != null ? detailDraftModel.details : "");
            notesEd.setHint("Notas, links ou detalhes...");
            notesEd.setHintTextColor(pal.textDim);
            notesEd.setTextColor(pal.textSecondary);
            notesEd.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
            notesEd.setMinLines(3);
            notesEd.setGravity(Gravity.TOP | Gravity.START);
            notesEd.setBackground(UiHelper.makeBox(pal.bgInput, pal.borderSubtle, UiHelper.dp(this, 1), UiHelper.dp(this, 16)));
            notesEd.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 12), UiHelper.dp(this, 14), UiHelper.dp(this, 12));
            notesEd.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    if (detailDraftModel != null) detailDraftModel.details = s.toString();
                }
            });
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nlp.bottomMargin = UiHelper.dp(this, 14);
            body.addView(notesEd, nlp);

            // Attribute pills (Status, Schedule, Priority, Tags) — refreshed in-place to preserve EditText focus
            HorizontalScrollView attrScroll = new HorizontalScrollView(this);
            attrScroll.setHorizontalScrollBarEnabled(false);
            LinearLayout attrRow = new LinearLayout(this);
            attrRow.setOrientation(LinearLayout.HORIZONTAL);
            attrScroll.addView(attrRow);
            LinearLayout.LayoutParams aslp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            aslp.bottomMargin = UiHelper.dp(this, 16);
            body.addView(attrScroll, aslp);

            // Checklist Steps Section — refreshed in-place to preserve EditText focus
            LinearLayout stepsCard = new LinearLayout(this);
            stepsCard.setOrientation(LinearLayout.VERTICAL);
            stepsCard.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 14), UiHelper.dp(this, 14), UiHelper.dp(this, 14));
            stepsCard.setBackground(UiHelper.makeBox(pal.bgSurface, pal.borderSubtle, UiHelper.dp(this, 1), UiHelper.dp(this, 18)));
            LinearLayout.LayoutParams stClp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            stClp.bottomMargin = UiHelper.dp(this, 14);
            body.addView(stepsCard, stClp);

            TextView metaInfo = new TextView(this);
            metaInfo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            metaInfo.setTextColor(pal.textDim);
            body.addView(metaInfo);

            Runnable[] refreshSections = new Runnable[1];
            refreshSections[0] = () -> {
                if (detailDraftModel == null) return;
                int gap = UiHelper.dp(this, 8);
                attrRow.removeAllViews();

                boolean isTrashed = detailDraftModel.deletedAt != null;
                if (isTrashed) {
                    addChipMargin(attrRow, UiHelper.makeChipButton(this, pal, "rotateCcw", "Restaurar",
                        pal.monoGreenSoft, pal.monoGreen, pal.monoGreenBorder, () -> {
                            store.restoreTask(this, detailDraftModel.id);
                            TaskItem refreshed = store.getTaskById(detailDraftModel.id);
                            if (refreshed != null) detailDraftModel = refreshed.copy();
                            refreshSections[0].run();
                            showToast("Tarefa restaurada.", null, null);
                        }), gap);
                } else {
                    addChipMargin(attrRow, UiHelper.makeChipButton(this, pal, detailDraftModel.completed ? "check" : "rotateCcw",
                        detailDraftModel.completed ? "Concluída" : "Concluir",
                        detailDraftModel.completed ? pal.monoGreenSoft : pal.bgSurface,
                        detailDraftModel.completed ? pal.monoGreen : pal.textPrimary,
                        detailDraftModel.completed ? pal.monoGreenBorder : pal.borderSubtle, () -> {
                            int pendingSteps = !detailDraftModel.completed ? countIncompleteSteps(detailDraftModel) : 0;
                            Runnable applyDetailToggle = () -> {
                                store.updateTask(this, detailDraftModel);
                                TaskItem before = store.toggleComplete(this, detailDraftModel.id, pendingSteps > 0);
                                TaskItem refreshed = store.getTaskById(detailDraftModel.id);
                                if (refreshed != null) detailDraftModel = refreshed.copy();
                                refreshSections[0].run();
                                if (before != null) {
                                    String msg = (before.recurrence != null && !before.completed)
                                        ? "Avançada para próxima ocorrência"
                                        : (!before.completed ? (pendingSteps > 0 ? "Tarefa e passos concluídos" : "Tarefa concluída") : "Tarefa reaberta");
                                    showToast(msg, "Desfazer", () -> {
                                        store.restoreSnapshot(this, before);
                                        TaskItem restored = store.getTaskById(before.id);
                                        if (restored != null) detailDraftModel = restored.copy();
                                        refreshSections[0].run();
                                    });
                                }
                            };
                            if (pendingSteps > 0) {
                                ModalDialogs.showIncompleteStepsConfirmDialog(this, pal, pendingSteps, applyDetailToggle);
                            } else {
                                applyDetailToggle.run();
                            }
                        }), gap);
                }

                String dLbl = detailDraftModel.dueDate != null
                    ? DateUtils.formatDateLabel(detailDraftModel.dueDate, detailDraftModel.dueTime) : "Sem data";
                if (detailDraftModel.recurrence != null) {
                    String rl = DateUtils.getRecurrenceLabel(detailDraftModel.recurrence);
                    if (rl != null) dLbl += " · " + rl;
                }
                addChipMargin(attrRow, UiHelper.makeChipButton(this, pal, "calendar", dLbl,
                    detailDraftModel.dueDate != null ? pal.monoCyanSoft : pal.bgSurface,
                    detailDraftModel.dueDate != null ? pal.monoCyan : pal.textSecondary,
                    detailDraftModel.dueDate != null ? pal.monoCyanBorder : pal.borderSubtle, () -> {
                        ModalDialogs.showScheduleDialog(this, pal, detailDraftModel.dueDate, detailDraftModel.dueTime,
                            detailDraftModel.recurrence, (d, t, r) -> {
                                detailDraftModel.dueDate = d;
                                detailDraftModel.dueTime = t;
                                detailDraftModel.recurrence = r;
                                store.updateTask(this, detailDraftModel);
                                refreshSections[0].run();
                            });
                    }), gap);

                String pLbl = "high".equals(detailDraftModel.priority) ? "Alta"
                    : ("medium".equals(detailDraftModel.priority) ? "Média" : "Baixa");
                addChipMargin(attrRow, UiHelper.makeChipButton(this, pal, "flag", pLbl,
                    pal.prioritySoft(detailDraftModel.priority),
                    pal.priorityColor(detailDraftModel.priority),
                    pal.priorityBorder(detailDraftModel.priority), () -> {
                        ModalDialogs.showPriorityDialog(this, pal, detailDraftModel.priority, p -> {
                            detailDraftModel.priority = p;
                            store.updateTask(this, detailDraftModel);
                            refreshSections[0].run();
                        });
                    }), gap);

                addChipMargin(attrRow, UiHelper.makeChipButton(this, pal, "tag",
                    detailDraftModel.tags.isEmpty() ? "Tags" : "Tags (" + detailDraftModel.tags.size() + ")",
                    !detailDraftModel.tags.isEmpty() ? pal.monoPurpleSoft : pal.bgSurface,
                    !detailDraftModel.tags.isEmpty() ? pal.monoPurple : pal.textSecondary,
                    !detailDraftModel.tags.isEmpty() ? pal.monoPurpleBorder : pal.borderSubtle, () -> {
                        ModalDialogs.showTagsDialog(this, pal, store, detailDraftModel.tags, sel -> {
                            detailDraftModel.tags = new ArrayList<>(sel);
                            store.updateTask(this, detailDraftModel);
                            refreshSections[0].run();
                        });
                    }), 0);

                stepsCard.removeAllViews();
                LinearLayout stHdr = new LinearLayout(this);
                stHdr.setOrientation(LinearLayout.HORIZONTAL);
                stHdr.setGravity(Gravity.CENTER_VERTICAL);
                TextView stTitle = new TextView(this);
                stTitle.setText("ETAPAS (" + detailDraftModel.steps.size() + ")");
                stTitle.setTextColor(pal.textMuted);
                stTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                stTitle.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                stHdr.addView(stTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                stHdr.addView(UiHelper.makeChipButton(this, pal, "edit", "Editar", pal.bgInput, pal.textSecondary, pal.borderSubtle, () -> {
                    ModalDialogs.showStepsDialog(this, pal, detailDraftModel.steps, updated -> {
                        detailDraftModel.steps = new ArrayList<>(updated);
                        store.updateTask(this, detailDraftModel);
                        refreshSections[0].run();
                    });
                }));
                stepsCard.addView(stHdr);

                for (int i = 0; i < detailDraftModel.steps.size(); i++) {
                    StepItem st = detailDraftModel.steps.get(i);
                    LinearLayout sRow = new LinearLayout(this);
                    sRow.setOrientation(LinearLayout.HORIZONTAL);
                    sRow.setGravity(Gravity.CENTER_VERTICAL);
                    sRow.setPadding(UiHelper.dp(this, 6), UiHelper.dp(this, 8), UiHelper.dp(this, 6), UiHelper.dp(this, 8));

                    FrameLayout box = new FrameLayout(this);
                    GradientDrawable bg = new GradientDrawable();
                    bg.setShape(GradientDrawable.RECTANGLE);
                    bg.setCornerRadius(UiHelper.dp(this, 6));
                    if (st.completed) bg.setColor(pal.monoCyan);
                    else bg.setStroke(UiHelper.dp(this, 1.5f), pal.textMuted);
                    box.setBackground(bg);
                    if (st.completed) {
                        box.addView(new VectorIconView(this, "check", pal.textInverse),
                            new FrameLayout.LayoutParams(UiHelper.dp(this, 12), UiHelper.dp(this, 12), Gravity.CENTER));
                    }
                    LinearLayout.LayoutParams bxLp = new LinearLayout.LayoutParams(UiHelper.dp(this, 18), UiHelper.dp(this, 18));
                    bxLp.setMarginEnd(UiHelper.dp(this, 10));
                    sRow.addView(box, bxLp);

                    TextView sTv = new TextView(this);
                    sTv.setText(st.title);
                    sTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                    sTv.setTextColor(st.completed ? pal.textDim : pal.textPrimary);
                    if (st.completed) sTv.setPaintFlags(sTv.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                    sRow.addView(sTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    sRow.setOnClickListener(v -> {
                        st.completed = !st.completed;
                        store.updateTask(this, detailDraftModel);
                        refreshSections[0].run();
                    });
                    stepsCard.addView(sRow);
                }

                // Quick inline add step inside detail view
                LinearLayout quickStepRow = new LinearLayout(this);
                quickStepRow.setOrientation(LinearLayout.HORIZONTAL);
                quickStepRow.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams qslp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                qslp.topMargin = UiHelper.dp(this, 10);

                EditText stepEd = new EditText(this);
                stepEd.setHint("Adicionar etapa rápida...");
                stepEd.setHintTextColor(pal.textDim);
                stepEd.setTextColor(pal.textPrimary);
                stepEd.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                stepEd.setSingleLine(true);
                stepEd.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 9), UiHelper.dp(this, 12), UiHelper.dp(this, 9));
                stepEd.setBackground(UiHelper.makeBox(pal.bgInput, pal.borderSubtle, UiHelper.dp(this, 1), UiHelper.dp(this, 12)));
                LinearLayout.LayoutParams selp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                selp.setMarginEnd(UiHelper.dp(this, 8));
                quickStepRow.addView(stepEd, selp);

                Runnable addStepAction = () -> {
                    String txt = stepEd.getText().toString().trim();
                    if (!txt.isEmpty()) {
                        detailDraftModel.steps.add(new StepItem(uid("step"), txt, false));
                        store.updateTask(this, detailDraftModel);
                        refreshSections[0].run();
                    }
                };
                stepEd.setOnEditorActionListener((v, actionId, event) -> {
                    if (actionId == EditorInfo.IME_ACTION_DONE) {
                        addStepAction.run();
                        return true;
                    }
                    return false;
                });
                quickStepRow.addView(UiHelper.makeChipButton(this, pal, "plus", "Adicionar",
                    pal.monoCyanSoft, pal.monoCyan, pal.monoCyanBorder, addStepAction));
                stepsCard.addView(quickStepRow, qslp);

                metaInfo.setText("Criada em " + DateUtils.formatDateTimeIso(detailDraftModel.createdAt)
                    + " · Atualizada em " + DateUtils.formatDateTimeIso(detailDraftModel.updatedAt));
            };
            refreshSections[0].run();

            sv.addView(body, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
            root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            detailOverlay.addView(root, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        // ==================== PERMISSIONS, SAF & TOAST ====================
        private void requestAndEnableNotifications() {
            if (Build.VERSION.SDK_INT >= 33 && !NotificationScheduler.hasNotificationPermission(this)) {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_POST_NOTIF);
                return;
            }
            store.setNotificationsEnabled(this, true);
            renderAll();
            showToast("Notificações ativadas.", null, null);
        }

        @Override
        public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
            super.onRequestPermissionsResult(requestCode, permissions, grantResults);
            if (requestCode == REQ_POST_NOTIF) {
                boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
                store.setNotificationsEnabled(this, granted);
                renderAll();
                showToast(granted ? "Notificações ativadas." : "Permissão negada.", null, null);
            }
        }

        private void openDataTransferModal() {
            ModalDialogs.showDataTransferDialog(this, pal, new ModalDialogs.DataTransferActions() {
                @Override public void onExportFile() {
                    String filename = "tarefas-backup-" + DateUtils.formatBackupFilenameTimestamp(new Date()) + ".json";
                    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("application/json");
                    intent.putExtra(Intent.EXTRA_TITLE, filename);
                    try {
                        startActivityForResult(intent, REQ_EXPORT_JSON);
                    } catch (Exception e) {
                        showToast("Nenhum gerenciador de arquivos disponível.", null, null);
                    }
                }

                @Override public void onCopyJson() {
                    try {
                        String json = store.exportJsonString();
                        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(ClipData.newPlainText("Tarefas Backup JSON", json));
                            showToast("JSON copiado para a área de transferência.", null, null);
                        }
                    } catch (Exception e) {
                        showToast("Erro ao gerar JSON.", null, null);
                    }
                }

                @Override public void onImportFile(String mode) {
                    pendingImportMode = mode;
                    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("*/*");
                    try {
                        startActivityForResult(intent, REQ_IMPORT_JSON);
                    } catch (Exception e) {
                        showToast("Nenhum seletor de arquivos disponível.", null, null);
                    }
                }

                @Override public void onImportText(String json, String mode) {
                    try {
                        ImportResult ir = store.importJsonString(MainActivity.this, json, mode);
                        renderAll();
                        showToast("Importadas " + ir.importedCount + " tarefa(s).", null, null);
                    } catch (Exception e) {
                        showToast("JSON inválido para importação.", null, null);
                    }
                }
            });
        }

        @Override
        protected void onActivityResult(int requestCode, int resultCode, Intent data) {
            super.onActivityResult(requestCode, resultCode, data);
            if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
            Uri uri = data.getData();

            if (requestCode == REQ_EXPORT_JSON) {
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os != null) {
                        os.write(store.exportJsonString().getBytes(StandardCharsets.UTF_8));
                        showToast("Backup .json salvo com sucesso.", null, null);
                    }
                } catch (Exception e) {
                    showToast("Falha ao salvar arquivo JSON.", null, null);
                }
            } else if (requestCode == REQ_IMPORT_JSON) {
                try (InputStream is = getContentResolver().openInputStream(uri);
                     BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line).append('\n');
                    ImportResult ir = store.importJsonString(this, sb.toString(), pendingImportMode);
                    renderAll();
                    showToast("Importadas " + ir.importedCount + " tarefa(s).", null, null);
                } catch (Exception e) {
                    showToast("Erro ao ler arquivo JSON.", null, null);
                }
            }
        }

        private void showToast(String message, String actionLabel, Runnable onAction) {
            if (toastHost == null) return;
            if (toastHideTask != null) mainHandler.removeCallbacks(toastHideTask);
            toastHost.removeAllViews();

            applyInsetsToLayout();

            LinearLayout pill = new LinearLayout(this);
            pill.setOrientation(LinearLayout.HORIZONTAL);
            pill.setGravity(Gravity.CENTER_VERTICAL);
            pill.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 10));
            pill.setBackground(UiHelper.makeBox(pal.bgToast, pal.borderDefault, UiHelper.dp(this, 1), UiHelper.dp(this, 999)));
            pill.setElevation(UiHelper.dp(this, 10));

            TextView msgTv = new TextView(this);
            msgTv.setText(message);
            msgTv.setTextColor(0xFFFCFCFA);
            msgTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            pill.addView(msgTv);

            if (actionLabel != null && onAction != null) {
                TextView actTv = new TextView(this);
                actTv.setText(actionLabel);
                actTv.setTextColor(0xFFFFD866);
                actTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                actTv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                actTv.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 6), UiHelper.dp(this, 8), UiHelper.dp(this, 6));
                actTv.setBackground(UiHelper.makeRipple(Color.TRANSPARENT, Color.TRANSPARENT, 0, UiHelper.dp(this, 99), pal));
                LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                alp.setMarginStart(UiHelper.dp(this, 8));
                actTv.setOnClickListener(v -> {
                    UiHelper.animatePress(v);
                    hideToast();
                    onAction.run();
                });
                pill.addView(actTv, alp);
            }

            toastHost.addView(pill);
            toastHost.setVisibility(View.VISIBLE);
            toastHost.setAlpha(0f);
            toastHost.setTranslationY(UiHelper.dp(this, 16));
            toastHost.animate().alpha(1f).translationY(0f).setDuration(180).setInterpolator(new DecelerateInterpolator()).start();

            toastHideTask = this::hideToast;
            mainHandler.postDelayed(toastHideTask, 3400);
        }

        private void hideToast() {
            if (toastHost == null || toastHost.getVisibility() != View.VISIBLE) return;
            toastHost.animate().alpha(0f).translationY(UiHelper.dp(this, 12)).setDuration(150)
                .withEndAction(() -> toastHost.setVisibility(View.GONE)).start();
        }

        private void showKeyboard(View v) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT);
        }

        private void hideKeyboard() {
            View cur = getCurrentFocus();
            if (cur == null) cur = rootContainer;
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && cur != null) imm.hideSoftInputFromWindow(cur.getWindowToken(), 0);
        }

        private void handleBackNavigation() {
            if (drawerOpen) {
                toggleDrawer(false);
            } else if (searchOpen) {
                closeSearch();
            } else if (selectedTaskId != null) {
                closeTaskDetail(true);
            } else if ("tags".equals(activeCategory) || "changelog".equals(activeCategory)) {
                activeCategory = "settings";
                renderAll();
            } else if (!"today".equals(activeCategory)) {
                activeCategory = "today";
                tagFilterId = null;
                renderAll();
            }
        }

        @Override
        @SuppressWarnings("deprecation")
        public void onBackPressed() {
            if (drawerOpen || searchOpen || selectedTaskId != null || !"today".equals(activeCategory)) {
                handleBackNavigation();
            } else {
                super.onBackPressed();
            }
        }
    }
}
