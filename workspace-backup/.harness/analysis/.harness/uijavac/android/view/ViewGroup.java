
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
