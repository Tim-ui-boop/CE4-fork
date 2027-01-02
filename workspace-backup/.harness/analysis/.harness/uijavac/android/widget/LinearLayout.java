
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
