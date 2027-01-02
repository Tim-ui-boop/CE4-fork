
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
