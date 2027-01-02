"""Compile RandomizerUi.java (the launcher settings UI) against minimal Android stubs.

The project's other checks compile only the deal classes; the launcher UI was previously
verified by inspection only. This builds just enough android.* plus an R stand-in to type
check the UI after edits.

  python3 .harness/analysis/check_ui_java.py
"""
import pathlib
import re
import shutil
import subprocess
import sys

ROOT = pathlib.Path(".")
APP = ROOT / "CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp"
OUT = ROOT / ".harness/uijavac"

STUBS = {
    "android/util/Log.java": """
package android.util;
public final class Log {
  public static int i(String t,String m){return 0;}
  public static int i(String t,String m,Throwable e){return 0;}
  public static int e(String t,String m){return 0;}
  public static int e(String t,String m,Throwable x){return 0;}
  public static int w(String t,String m){return 0;}
  public static int d(String t,String m){return 0;}
}
""",
    "android/R.java": """
package android;
public final class R { public static final class string { public static final int ok=1; public static final int cancel=2; } }
""",
    "android/content/res/Resources.java": """
package android.content.res;
import android.util.DisplayMetrics;
public class Resources { public String getString(int id){return null;} public int getInteger(int id){return 0;}
  public DisplayMetrics getDisplayMetrics(){return null;} }
""",
    "android/util/DisplayMetrics.java": """
package android.util;
public class DisplayMetrics { public float density=1f; public int widthPixels; public int heightPixels; }
""",
    "android/content/Context.java": """
package android.content;
public class Context { public SharedPreferences getSharedPreferences(String n,int m){return null;} }
""",
    "android/content/SharedPreferences.java": """
package android.content;
public interface SharedPreferences {
  boolean contains(String k);
  String getString(String k,String d);
  boolean getBoolean(String k,boolean d);
  int getInt(String k,int d);
  long getLong(String k,long d);
  Editor edit();
  interface Editor {
    Editor putString(String k,String v);
    Editor putBoolean(String k,boolean v);
    Editor putInt(String k,int v);
    Editor putLong(String k,long v);
    boolean commit();
    void apply();
  }
}
""",
    "android/content/DialogInterface.java": """
package android.content;
public interface DialogInterface { interface OnClickListener { void onClick(DialogInterface d,int w); } }
""",
    "android/graphics/Typeface.java": """
package android.graphics;
public final class Typeface { public static final Typeface DEFAULT_BOLD=null; public static final Typeface DEFAULT=null; }
""",
    "android/text/Editable.java": """
package android.text;
public interface Editable extends CharSequence { }
""",
    "android/text/InputType.java": """
package android.text;
public interface InputType { int TYPE_CLASS_NUMBER=2; int TYPE_CLASS_TEXT=1; }
""",
    "android/text/TextWatcher.java": """
package android.text;
public interface TextWatcher {
  void beforeTextChanged(CharSequence s,int a,int b,int c);
  void onTextChanged(CharSequence s,int a,int b,int c);
  void afterTextChanged(Editable s);
}
""",
    "android/view/Gravity.java": """
package android.view;
public final class Gravity { public static final int CENTER_VERTICAL=16; public static final int START=3; }
""",
    "android/view/View.java": """
package android.view;
public class View {
  public void setPadding(int l,int t,int r,int b){}
  public void setVisibility(int v){}
  public static final int VISIBLE=0;
  public interface OnClickListener { void onClick(View v); }
  public void setOnClickListener(OnClickListener l){}
  public void setEnabled(boolean e){}
  public void setLayoutParams(ViewGroup.LayoutParams p){}
}
""",
    "android/view/ViewGroup.java": """
package android.view;
public class ViewGroup extends View {
  public static class LayoutParams {
    public static final int MATCH_PARENT=-1; public static final int WRAP_CONTENT=-2;
    public int width,height,topMargin,leftMargin;
    public LayoutParams(int w,int h){width=w;height=h;}
  }
  public void addView(View v){}
  public void addView(View v,LayoutParams p){}
  public void removeAllViews(){}
}
""",
    "android/widget/TextView.java": """
package android.widget;
import android.view.View;
public class TextView extends View {
  public TextView(android.content.Context c){}
  public void setText(CharSequence s){}
  public void setText(int id){}
  public void setTextSize(float s){}
  public void setTypeface(android.graphics.Typeface t){}
  public CharSequence getText(){return null;}
}
""",
    "android/widget/Button.java": """
package android.widget;
public class Button extends TextView { public Button(android.content.Context c){super(c);} }
""",
    "android/widget/CheckBox.java": """
package android.widget;
public class CheckBox extends Button {
  public interface OnCheckedChangeListener { void onCheckedChanged(CompoundButton b,boolean on); }
  public CheckBox(android.content.Context c){super(c);}
  public void setChecked(boolean b){}
  public boolean isChecked(){return false;}
  public void setOnCheckedChangeListener(OnCheckedChangeListener l){}
}
""",
    "android/widget/CompoundButton.java": """
package android.widget;
public class CompoundButton extends Button {
  public CompoundButton(android.content.Context c){super(c);}
}
""",
    "android/widget/EditText.java": """
package android.widget;
import android.text.Editable;
import android.text.TextWatcher;
public class EditText extends TextView {
  public EditText(android.content.Context c){super(c);}
  public void setInputType(int t){}
  public void setSingleLine(boolean b){}
  public void addTextChangedListener(TextWatcher w){}
  public Editable getText(){return null;}
}
""",
    "android/widget/LinearLayout.java": """
package android.widget;
import android.view.View;
import android.view.ViewGroup;
public class LinearLayout extends ViewGroup {
  public static final int VERTICAL=1; public static final int HORIZONTAL=0;
  public LinearLayout(android.content.Context c){}
  public void setOrientation(int o){}
  public void setGravity(int g){}
  public static class LayoutParams extends ViewGroup.LayoutParams {
    public float weight;
    public LayoutParams(int w,int h){super(w,h);}
    public LayoutParams(int w,int h,float wt){super(w,h);weight=wt;}
  }
}
""",
    "android/widget/ScrollView.java": """
package android.widget;
public class ScrollView extends android.view.ViewGroup {
  public ScrollView(android.content.Context c){}
}
""",
    "android/app/AlertDialog.java": """
package android.app;
import android.content.DialogInterface;
import android.view.View;
public class AlertDialog {
  public static class Builder {
    public Builder(android.content.Context c){}
    public Builder setTitle(CharSequence t){return this;}
    public Builder setMessage(CharSequence m){return this;}
    public Builder setView(View v){return this;}
    public Builder setPositiveButton(CharSequence t,DialogInterface.OnClickListener l){return this;}
    public Builder setPositiveButton(int id,DialogInterface.OnClickListener l){return this;}
    public Builder setNegativeButton(int id,DialogInterface.OnClickListener l){return this;}
    public Builder setNeutralButton(int id,DialogInterface.OnClickListener l){return this;}
    public Builder setNegativeButton(CharSequence t,DialogInterface.OnClickListener l){return this;}
    public Builder setNeutralButton(CharSequence t,DialogInterface.OnClickListener l){return this;}
    public AlertDialog create(){return null;}
    public AlertDialog show(){return null;}
  }
  public void dismiss(){}
}
""",
    "android/app/Activity.java": """
package android.app;
import android.content.SharedPreferences;
public class Activity extends android.content.Context {
  public static final int MODE_PRIVATE=0;
  public void runOnUiThread(Runnable r){}
  public final String getString(int id){return null;}
  public final CharSequence getText(int id){return null;}
  public void setTitle(CharSequence t){}
  public void finish(){}
  public android.content.res.Resources getResources(){return null;}
}
""",
}


def main() -> int:
    if OUT.exists():
        shutil.rmtree(OUT)
    OUT.mkdir(parents=True)

    for rel, body in STUBS.items():
        p = OUT / rel
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(body)

    srcs = sorted(APP.glob("*.java"))
    ui = (APP / "RandomizerUi.java").read_text()
    # Everything RandomizerUi touches by name must resolve except R, which is generated.
    ids = sorted(set(re.findall(r"R\.string\.(\w+)", ui)))
    rcls = ["package com.ast.re4decomp;", "public final class R {", "  public static final class string {"]
    for i, name in enumerate(ids):
        rcls.append("    public static final int %s = %d;" % (name, 1000 + i))
    rcls += ["  }", "}", ""]
    (OUT / "R.java").write_text("\n".join(rcls))

    keep = [
        "RandomizerUi.java", "EnemyShuffle.java", "EnemyRooms.java", "EnemySoundPlanner.java", "BriefcaseShuffle.java",
        "MerchantShuffle.java", "ItemShuffle.java", "DoorCatalog.java", "DoorShuffle.java",
        "DoorParity.java", "DoorAnchors.java", "DoorState.java", "DoorProof.java", "PcDoorRoute.java",
        "WeaponStatsShuffle.java", "Log.java",
    ]
    files = [APP / f for f in keep if f != "Log.java"]
    files.append(OUT / "android/util/Log.java")
    # ImportManager is referenced for its data root only; stub it minimally.
    (OUT / "ImportManager.java").write_text(
        "package com.ast.re4decomp;\npublic class ImportManager { public java.io.File root; }\n")
    files.append(OUT / "ImportManager.java")
    files.append(OUT / "R.java")
    for src in srcs:
        if src.name in keep:
            continue
        if src.name in ("R.java",):
            continue
    # Compile the UI plus the classes it depends on, with sources on the sourcepath so
    # referenced helpers resolve lazily as needed.
    stub_java = [str(p) for p in sorted(OUT.rglob("*.java")) if "android/" not in str(p).replace("\\", "/")]
    cmd = ["javac", "-nowarn", "-implicit:none", "-d", str(OUT / "classes"),
           "-sourcepath", "%s:%s" % (APP, OUT)] + [str(f) for f in files] + stub_java
    proc = subprocess.run(cmd, capture_output=True, text=True)
    print(proc.stdout.strip() or "(no warnings)")
    print(proc.stderr.strip() or "(no errors)")
    if proc.returncode == 0:
        print("[OK] RandomizerUi.java and the 8 deal classes compiled cleanly")
    sys.exit(proc.returncode)


if __name__ == "__main__":
    raise SystemExit(main())
