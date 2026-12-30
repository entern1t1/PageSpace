package com.xz1.reader;
import android.content.Context;
import android.graphics.*;
import android.text.*;
import android.widget.ImageView;
final class Jacket extends androidx.appcompat.widget.AppCompatImageView {
 final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 final TextPaint letters=new TextPaint(Paint.ANTI_ALIAS_FLAG);
 Book book;
 static final int[][] colors={{0xff263d3c,0xff6a9690,0xff9cb8b0},{0xff26334d,0xff778cb7,0xffa0afce},{0xff663e38,0xffb68476,0xffdab7a6},{0xff423c55,0xff8c82ae,0xffc0b7d1},{0xff534a35,0xffa38b57,0xffd0c099}};
 Jacket(Context c){super(c);setScaleType(ScaleType.CENTER_CROP);setElevation(2);setBackgroundColor(Color.TRANSPARENT);}
 protected void onMeasure(int w,int h){int width=MeasureSpec.getSize(w);super.onMeasure(w,MeasureSpec.makeMeasureSpec((int)(width*1.48f),MeasureSpec.EXACTLY));}
 protected void onDraw(Canvas c){
  if(book==null)return;int w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
  Path clip=new Path();clip.addRoundRect(new RectF(0,0,w,h),w*.055f,w*.055f,Path.Direction.CW);c.save();c.clipPath(clip);
  if(getDrawable()!=null){c.drawColor(Color.WHITE);super.onDraw(c);}else{
   int seed=book.title.hashCode()&0x7fffffff;int[] col=colors[seed%colors.length];c.drawColor(col[0]);
   paint.setColor(col[2]);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1,w*.008f));c.drawRoundRect(w*.075f,h*.046f,w*.925f,h*.954f,w*.016f,w*.016f,paint);paint.setStyle(Paint.Style.FILL);paint.setColor(col[1]);c.drawRoundRect(w*.12f,h*.67f,w*.47f,h*.89f,w*.017f,w*.017f,paint);paint.setColor(col[2]);c.drawRoundRect(w*.51f,h*.63f,w*.88f,h*.89f,w*.017f,w*.017f,paint);
   letters.setColor(0xfff1efe7);letters.setTypeface(Typeface.SERIF);letters.setTextSize(w*(book.title.length()>9?.116f:.145f));
   StaticLayout title=StaticLayout.Builder.obtain(book.title,0,book.title.length(),letters,(int)(w*.78f)).setMaxLines(3).setEllipsize(TextUtils.TruncateAt.END).setLineSpacing(0,1.06f).build();
   c.save();c.translate(w*.115f,h*.095f);title.draw(c);c.restore();
   letters.setTextSize(.067f*w);c.drawText(TextUtils.ellipsize(book.author,letters,.77f*w,TextUtils.TruncateAt.END).toString(),w*.12f,h*.495f,letters);
  }
  paint.setShader(new LinearGradient(0,0,w*.085f,0,new int[]{0x55000000,0x16ffffff,0x33000000,0x00000000},new float[]{0,.28f,.53f,1},Shader.TileMode.CLAMP));c.drawRect(0,0,w*.085f,h,paint);paint.setShader(null);c.restore();
 }
}
