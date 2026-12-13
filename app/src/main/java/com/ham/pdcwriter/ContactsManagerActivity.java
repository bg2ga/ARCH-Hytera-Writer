package com.ham.pdcwriter;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;

public class ContactsManagerActivity extends SwipeBackActivity {
    private final List<Integer> rows=new ArrayList<>();
    private ListView list; private TextView status; private RcdbWorkspace ws; private ContactAdapter adapter;

    @Override protected void onCreate(Bundle b){super.onCreate(b);ws=RcdbWorkspace.get(this);buildUi();reload();}

    private void buildUi(){
        LinearLayout root=UiKit.root(this); root.addView(UiKit.title(this,"通讯录管理"));
        root.addView(UiKit.text(this,"个呼、组呼、全呼均保存在 RCDB 工作区，最终由主界面统一写入。",11,UiKit.MUTED));
        LinearLayout head=UiKit.row(this);head.setBackground(UiKit.rounded(UiKit.TABLE_HEADER,8,this));
        head.addView(cell("名称",1.4f,true),new LinearLayout.LayoutParams(0,UiKit.dp(this,34),1.4f));
        head.addView(cell("DMR ID",1.1f,true),new LinearLayout.LayoutParams(0,UiKit.dp(this,34),1.1f));
        head.addView(cell("呼叫类型",0.8f,true),new LinearLayout.LayoutParams(0,UiKit.dp(this,34),0.8f));root.addView(head);
        list=new ListView(this);adapter=new ContactAdapter();list.setAdapter(adapter);list.setBackgroundColor(android.graphics.Color.WHITE);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener(){public void onItemClick(AdapterView<?> p,View v,int pos,long id){editDialog(rows.get(pos));}});
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener(){public boolean onItemLongClick(AdapterView<?> p,View v,int pos,long id){deleteDialog(rows.get(pos));return true;}});
        root.addView(list,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        status=UiKit.status(this);root.addView(status);
        LinearLayout actions=UiKit.row(this);Button add=UiKit.button(this,"＋ 新增联系人",UiKit.ACCENT);add.setOnClickListener(new View.OnClickListener(){public void onClick(View v){editDialog(-1);}});actions.addView(add,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));root.addView(actions);setContentView(root);
    }
    private TextView cell(String s,float size,boolean head){TextView v=UiKit.text(this,s,10.5f,head?android.graphics.Color.WHITE:UiKit.TEXT);if(head)v.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);v.setPadding(UiKit.dp(this,5),0,UiKit.dp(this,4),0);return v;}
    private void reload(){try{RcdbFile t=ws.contactsTable();rows.clear();for(int i=0;i<t.count();i++)rows.add(i);adapter.notifyDataSetChanged();status.setText("共 "+rows.size()+" 条联系人 · 点按编辑，长按删除");}catch(Throwable e){status.setText("读取失败："+MainActivity.shortError(e));}}
    private static String typeName(int t){return t==1?"组呼":t==2?"全呼":"个呼";}
    private void editDialog(final int index){
        try{
            RcdbFile t=ws.contactsTable();String name=index>=0?t.alias(index):"";int cid=index>=0?t.getInt(index,32):0;int type=index>=0?t.getInt(index,36):0;
            LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(UiKit.dp(this,16),UiKit.dp(this,8),UiKit.dp(this,16),0);
            EditText alias=UiKit.input(this,"联系人名称",name,false);alias.setSelectAllOnFocus(true);form.addView(alias);
            EditText id=UiKit.input(this,"DMR ID",cid==0?"":String.valueOf(cid),false);id.setInputType(InputType.TYPE_CLASS_NUMBER);id.setSelectAllOnFocus(true);form.addView(id);
            Spinner typeSpinner=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"个呼","组呼","全呼"});a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);typeSpinner.setAdapter(a);typeSpinner.setSelection(type>=0&&type<=2?type:0);form.addView(typeSpinner);
            ScrollView scroll=new ScrollView(this);scroll.addView(form);
            new AlertDialog.Builder(this).setTitle(index>=0?"编辑联系人":"新增联系人").setView(scroll)
                .setPositiveButton("保存",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){save(index,alias.getText().toString(),parse(id.getText().toString()),typeSpinner.getSelectedItemPosition());}})
                .setNegativeButton("取消",null).show();
        }catch(Throwable e){status.setText("打开联系人失败："+MainActivity.shortError(e));}
    }
    private void save(final int index,final String name,final int cid,final int type){
        new Thread(new Runnable(){public void run(){try{
            if(name.trim().isEmpty())throw new Exception("联系人名称不能为空");if(cid<1||cid>16777215)throw new Exception("DMR ID 范围应为 1-16777215");
            RcdbFile t=ws.contactsTable();byte[] r=index>=0?t.record(index):(t.count()>0?t.record(t.count()-1):new byte[40]);int target=index;
            if(target<0){t.appendRecord(r);target=t.count()-1;}
            t.setAlias(target,ChineseText.toDevice(name.trim()));t.setInt(target,32,cid);t.setInt(target,36,type);ws.saveContacts();
            runOnUiThread(new Runnable(){public void run(){reload();status.setText("联系人已保存到工作区，尚未写入设备");}});
        }catch(final Throwable e){runOnUiThread(new Runnable(){public void run(){status.setText("保存失败："+MainActivity.shortError(e));}});}}},"contact-save").start();
    }
    private void deleteDialog(final int index){try{RcdbFile t=ws.contactsTable();new AlertDialog.Builder(this).setTitle("删除联系人").setMessage(t.alias(index)+"\n\n只从工作区删除，最终统一写入设备。").setPositiveButton("删除",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){delete(index);}}).setNegativeButton("取消",null).show();}catch(Throwable e){status.setText("删除失败："+MainActivity.shortError(e));}}
    private void delete(final int index){new Thread(new Runnable(){public void run(){try{ws.contactsTable().removeRecord(index);ws.saveContacts();runOnUiThread(new Runnable(){public void run(){reload();status.setText("联系人已从工作区删除");}});}catch(final Throwable e){runOnUiThread(new Runnable(){public void run(){status.setText("删除失败："+MainActivity.shortError(e));}});}}},"contact-delete").start();}
    private static int parse(String s){try{return Integer.parseInt(s.trim());}catch(Throwable t){return 0;}}
    private final class ContactAdapter extends BaseAdapter{
        public int getCount(){return rows.size();}public Object getItem(int p){return rows.get(p);}public long getItemId(int p){return p;}
        public View getView(int p,View cv,ViewGroup parent){try{RcdbFile t=ws.contactsTable();int i=rows.get(p);LinearLayout row=UiKit.row(ContactsManagerActivity.this);row.setBackgroundColor(p%2==0?android.graphics.Color.WHITE:UiKit.ROW_ALT);row.setMinimumHeight(UiKit.dp(ContactsManagerActivity.this,54));row.addView(cell(t.alias(i),1.4f,false),new LinearLayout.LayoutParams(0,UiKit.dp(ContactsManagerActivity.this,54),1.4f));row.addView(cell(String.valueOf(t.getInt(i,32)),1.1f,false),new LinearLayout.LayoutParams(0,UiKit.dp(ContactsManagerActivity.this,54),1.1f));row.addView(cell(typeName(t.getInt(i,36)),0.8f,false),new LinearLayout.LayoutParams(0,UiKit.dp(ContactsManagerActivity.this,54),0.8f));return row;}catch(Throwable e){return UiKit.text(ContactsManagerActivity.this,"读取失败",12,UiKit.WARN);}}
    }
}
