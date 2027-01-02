
package android.widget;
public class CheckBox extends Button {
  public interface OnCheckedChangeListener { void onCheckedChanged(CompoundButton b,boolean on); }
  public CheckBox(android.content.Context c){super(c);}
  public void setChecked(boolean b){}
  public boolean isChecked(){return false;}
  public void setOnCheckedChangeListener(OnCheckedChangeListener l){}
}
