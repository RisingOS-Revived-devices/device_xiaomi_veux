package miuix.appcompat.app;
import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
// 6.2 (1+6.2.000360.1) names: H title, n message, J view, B positive, s negative, u neutral, K show.
public class AlertDialog {
    public void dismiss() {}
    public static class a {
        public a(Context c) {}
        public final void H(CharSequence title) {}
        public final void n(CharSequence message) {}
        public final void J(View v) {}
        public final void B(CharSequence positive, DialogInterface.OnClickListener l) {}
        public final void s(CharSequence negative, DialogInterface.OnClickListener l) {}
        public final void u(CharSequence neutral, DialogInterface.OnClickListener l) {}
        public final AlertDialog K() { return null; }
    }
}
