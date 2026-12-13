package com.ham.pdcwriter;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;

public class ScanGroupActivity extends SwipeBackActivity {
    private final List<Integer> rows=new ArrayList<>();
    private ListView list; private TextView status; private RcdbWorkspace ws; private Adapter adapter;
    @Override protected void onCreate(Bundle b){super.onCreate(b);ws=RcdbWorkspace.get(this);build();reload();}
    private void build(){
        LinearLayout root=UiKit.root(this);root.addView(UiKit.title(this,"扫描组管理"));root.addView(UiKit.text(this,"新增、编辑、删除扫描组；修改只进入 RCDB 工作区。",11,UiKit.MUTED));
        list=new ListView(this);adapter=new Adapter();list.setAdapter(adapter);list.setBackgroundColor(android.graphics.Color.WHITE);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener(){public void onItemClick(AdapterView<?> p,View v,int pos,long id){editDialog(rows.get(pos));}});
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener(){public boolean onItemLongClick(AdapterView<?> p,View v,int pos,long id){deleteDialog(rows.get(pos));return true;}});
        root.addView(list,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));status=UiKit.status(this);root.addView(status);
        Button add=UiKit.button(this,"＋ 新增扫描组",UiKit.ACCENT);add.setOnClickListener(new View.OnClickListener(){public void onClick(View v){editDialog(-1);}});root.addView(add);setContentView(root);
    }
    private void reload(){try{RcdbFile c=ws.scanConfigTable();rows.clear();for(int i=0;i<c.count();i++)rows.add(i);adapter.notifyDataSetChanged();status.setText("共 "+rows.size()+" 个扫描组 · 点按编辑名称，长按删除");}catch(Throwable e){status.setText("读取失败："+MainActivity.shortError(e));}}
    private int memberCount(int index){try{return ws.scanListTable().getBits(index,4,0,16);}catch(Throwable t){return 0;}}
    private void editDialog(final int index){
        try{String name=index>=0?ws.scanConfigTable().alias(index):"";EditText input=UiKit.input(this,"扫描组名称",name,false);input.setSelectAllOnFocus(true);
            LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(UiKit.dp(this,16),UiKit.dp(this,8),UiKit.dp(this,16),0);box.addView(input);box.addView(UiKit.text(this,index>=0?"当前成员数："+memberCount(index):"新扫描组默认没有成员，写入后可在完整参数中继续设置。",11,UiKit.MUTED));
            ScrollView scroll=new ScrollView(this);scroll.addView(box);
            AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(index>=0?"编辑扫描组":"新增扫描组").setView(scroll).setPositiveButton("保存",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){save(index,input.getText().toString());}}).setNegativeButton("取消",null);
            if(index>=0)b.setNeutralButton("选择成员",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){editMembers(index);}});
            b.show();
        }catch(Throwable e){status.setText("打开失败："+MainActivity.shortError(e));}
    }
    private void save(final int index,final String name){new Thread(new Runnable(){public void run(){try{if(name.trim().isEmpty())throw new Exception("扫描组名称不能为空");RcdbFile c=ws.scanConfigTable(),l=ws.scanListTable();if(index>=0){c.setAlias(index,ChineseText.toDevice(name.trim()));}else{byte[] cr=c.count()>0?c.record(c.count()-1):new byte[52];byte[] lr=l.count()>0?l.record(l.count()-1):new byte[330];c.appendRecord(cr);l.appendRecord(lr);int ni=c.count()-1;c.setAlias(ni,ChineseText.toDevice(name.trim()));l.setBits(ni,0,0,16,ni);l.setBits(ni,4,0,16,0);}ws.saveScanGroups();runOnUiThread(new Runnable(){public void run(){reload();status.setText("扫描组已保存到工作区，尚未写入设备");}});}catch(final Throwable e){runOnUiThread(new Runnable(){public void run(){status.setText("保存失败："+MainActivity.shortError(e));}});}}},"scan-save").start();}
    private void editMembers(final int groupIndex){
        try{RcdbFile d=ws.digitalTable(),l=ws.scanListTable();int count=l.getBits(groupIndex,4,0,16);boolean[] checked=new boolean[d.count()];String[] names=new String[d.count()];
            for(int i=0;i<d.count();i++)names[i]=d.alias(i)+"  ["+i+"]";
            for(int j=0;j<count&&j<32;j++){int ref=l.getBits(groupIndex,16+j*4,0,16);if(ref>0&&ref<=d.count())checked[ref-1]=true;}
            new AlertDialog.Builder(this).setTitle("选择扫描组数字信道").setMultiChoiceItems(names,checked,new DialogInterface.OnMultiChoiceClickListener(){public void onClick(DialogInterface dialog,int which,boolean isChecked){checked[which]=isChecked;}})
                .setPositiveButton("保存成员",new DialogInterface.OnClickListener(){public void onClick(DialogInterface dialog,int w){saveMembers(groupIndex,checked);}}).setNegativeButton("取消",null).show();
        }catch(Throwable e){status.setText("成员读取失败："+MainActivity.shortError(e));}
    }
    private void saveMembers(final int groupIndex,final boolean[] checked){new Thread(new Runnable(){public void run(){try{RcdbFile l=ws.scanListTable();int w=0;for(int i=0;i<checked.length&&w<32;i++)if(checked[i]){int off=16+w*4;l.setBits(groupIndex,off,0,16,i+1);l.setBits(groupIndex,off+2,0,16,(w+1)*4);w++;}l.setBits(groupIndex,4,0,16,w);ws.saveScanGroups();runOnUiThread(new Runnable(){public void run(){reload();status.setText("扫描组成员已保存，尚未写入设备");}});}catch(final Throwable e){runOnUiThread(new Runnable(){public void run(){status.setText("成员保存失败："+MainActivity.shortError(e));}});}}},"scan-members").start();}

    private void deleteDialog(final int index){try{new AlertDialog.Builder(this).setTitle("删除扫描组").setMessage(ws.scanConfigTable().alias(index)+"\n\n会同步清理数字信道中的扫描组引用。").setPositiveButton("删除",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){delete(index);}}).setNegativeButton("取消",null).show();}catch(Throwable e){status.setText("删除失败："+MainActivity.shortError(e));}}
    private void delete(final int index){new Thread(new Runnable(){public void run(){try{int removed=index+1;RcdbFile d=ws.digitalTable();for(int i=0;i<d.count();i++){int use=d.getBits(i,58,3,2);int ref=d.getBits(i,57,0,8);if(use==1){if(ref==removed)d.setBits(i,57,0,8,0);else if(ref>removed)d.setBits(i,57,0,8,ref-1);}}ws.scanConfigTable().removeRecord(index);ws.scanListTable().removeRecord(index);ws.saveScanGroups();d.write(new java.io.File(ws.dmrDir(),"DMR_C_DChannel"));runOnUiThread(new Runnable(){public void run(){reload();status.setText("扫描组已从工作区删除");}});}catch(final Throwable e){runOnUiThread(new Runnable(){public void run(){status.setText("删除失败："+MainActivity.shortError(e));}});}}},"scan-delete").start();}
    private final class Adapter extends BaseAdapter{public int getCount(){return rows.size();}public Object getItem(int p){return rows.get(p);}public long getItemId(int p){return p;}public View getView(int p,View cv,ViewGroup parent){try{int i=rows.get(p);LinearLayout row=UiKit.row(ScanGroupActivity.this);row.setBackgroundColor(p%2==0?android.graphics.Color.WHITE:UiKit.ROW_ALT);row.setMinimumHeight(UiKit.dp(ScanGroupActivity.this,58));TextView name=UiKit.text(ScanGroupActivity.this,ws.scanConfigTable().alias(i),13,UiKit.PRIMARY);name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);TextView cnt=UiKit.text(ScanGroupActivity.this,"成员 "+memberCount(i),11,UiKit.MUTED);row.addView(name,new LinearLayout.LayoutParams(0,UiKit.dp(ScanGroupActivity.this,58),1));row.addView(cnt,new LinearLayout.LayoutParams(UiKit.dp(ScanGroupActivity.this,100),UiKit.dp(ScanGroupActivity.this,58)));return row;}catch(Throwable e){return UiKit.text(ScanGroupActivity.this,"读取失败",12,UiKit.WARN);}}}
}
