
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
    public Builder setNegativeButton(CharSequence t,DialogInterface.OnClickListener l){return this;}
    public Builder setNeutralButton(CharSequence t,DialogInterface.OnClickListener l){return this;}
    public AlertDialog create(){return null;}
    public AlertDialog show(){return null;}
  }
  public void dismiss(){}
}
