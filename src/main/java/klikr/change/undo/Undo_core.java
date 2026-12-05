// Copyright (c) 2025 Philippe Gentric
// SPDX-License-Identifier: MIT

package klikr.change.undo;

import klikr.settings.*;
import klikr.util.Kontext;
import klikr.change.active_list_stage.Datetime_to_signature_source;
import klikr.look.my_i18n.My_I18n;
import klikr.change.old_and_new.Command;
import klikr.change.old_and_new.Old_and_new_Path;
import klikr.change.old_and_new.Status;
import klikr.util.log.Logger;
import klikr.util.ui.Popups;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.*;

//**********************************************************
public class Undo_core implements Datetime_to_signature_source
//**********************************************************
{
    private final static boolean dbg = false;
    private final Kontext context;
    static final boolean ultra_dbg = false;
    private static final String key_base = "undo_item_"; // name of items about this in properties file
    public static final String HOW_MANY = "_how_many";
    private static File_storage file_storage;

    //**********************************************************
    public Undo_core(String undo_filename, Kontext context)
    //**********************************************************
    {
        this.context = context;
        file_storage = new File_storage_using_Properties("Undo DB", undo_filename, true, context);
        List<Undo_item> l = read_all_undo_items_from_disk();
        if (dbg) context.log("undo store "+l.size()+" items loaded from "+undo_filename);
    }


    //**********************************************************
    boolean check_validity_internal(Undo_item undo_item)
    //**********************************************************
    {
        int valid = 0;
        for (Old_and_new_Path e : undo_item.oans)
        {
            Old_and_new_Path r = e.reverse_for_restore();
            if ( r.old_Path == null)
            {
                context.log("nope, cannot undo this : "+r.to_string());
                continue;
            }
            if ( Files.exists(r.old_Path))
            {
                valid++;
            }
            else
            {
                context.log("\n\n\nIGNORED: this undo item is now invalid, as the source file is not where mentioned in the record... it was probably moved since?\n\n\n");
            }
        }
        if ( valid == 0) return false;
        return true;
    }


    //**********************************************************
    @Override
    public Map<LocalDateTime, String> get_map_of_date_to_signature()
    //**********************************************************
    {
        List<Undo_item> ll = read_all_undo_items_from_disk();
        Map<LocalDateTime, String> returned = new HashMap<>();
        for ( Undo_item ui: ll)
        {
            returned.put(ui.time_stamp,ui.signature());
        }
        return returned;
    }



    //**********************************************************
    public Map<String, Undo_item> get_signature_to_undo_item_map()
    //**********************************************************
    {
        if ( dbg) context.log("reading undo items from disk");
        Map<String, Undo_item> returned = new HashMap<>();
        List<Undo_item> ll = read_all_undo_items_from_disk();
        for ( Undo_item ui: ll)
        {
            returned.put(ui.signature(),ui);
        }
        return returned;
    }




    //**********************************************************
    public void add(Undo_item ui)
    //**********************************************************
    {
        if ( dbg) context.log("Undo_core add:"+ui.to_string());
        write_one_undo_item_to_disk(ui);
    }


    //**********************************************************
    private static String generate_key_for_old_path(UUID index, int j)
    //**********************************************************
    {
        return key_base+index+"_old_"+j;
    }
    //**********************************************************
    private static String generate_key_for_new_path(UUID index, int j)
    //**********************************************************
    {
        return key_base+index+"_new_"+j;
    }
    //**********************************************************
    private static String generate_key_for_datetime(UUID index)
    //**********************************************************
    {
        return key_base+index+"_datetime";
    }
    //**********************************************************
    private static String generate_key_for_how_many_oans(UUID index)
    //**********************************************************
    {
        return key_base+index+ HOW_MANY;
    }
    //**********************************************************
    private static UUID extract_index(String s, Kontext context)
    //**********************************************************
    {
        UUID returned;
        if ( ultra_dbg) context.log("extract_index from:->"+s+"<-");
        String ii = s.substring(s.indexOf(key_base)+key_base.length());
        if ( ultra_dbg) context.log("extract_index from:"+ii);
        ii = ii.substring(0,ii.indexOf(HOW_MANY));
        if ( ultra_dbg) context.log("extract_index from:"+ii);
        returned = UUID.fromString(ii);
        if ( ultra_dbg) context.log("extract_index :"+returned);
        return returned;
    }

    //**********************************************************
    public void remove_all_undo_items_from_property_file()
    //**********************************************************
    {
        String s1 = My_I18n.get_I18n_string("Warning_delete_undo", context);
        if (!Popups.popup_ask_for_confirmation(Logger.warning+" "+ s1, "", context)) return;

        List<String> set = file_storage.get_all_keys();


        for ( String k : set)
        {
            if ( !k.startsWith(key_base)) continue;
            if (!k.endsWith(HOW_MANY)) continue;

            UUID index = extract_index(k,context);
            int number_of_oan = Integer.parseInt(file_storage.get(k));
            if ( dbg) context.log("\nremove_all_undo_items_from_property_file index = "+index+" has "+number_of_oan+ " oans");
            {
                String key = generate_key_for_datetime(index);
                String new_path_string = file_storage.get(key);
                if ( new_path_string != null)
                {
                    if ( dbg) context.log("removed: "+key);
                    file_storage.remove(key);
                }
            }
            {
                String key = generate_key_for_how_many_oans(index);
                String new_path_string = file_storage.get(key);
                if ( new_path_string != null)
                {
                    if ( dbg) context.log("removed: "+key);
                    file_storage.remove(key);
                }
            }
            for (int j = 0 ;j < number_of_oan; j++)
            {
                {
                    String key = generate_key_for_old_path(index, j);
                    String old_path_string = file_storage.get(key);
                    if (old_path_string != null)
                    {
                        if ( dbg) context.log("removed: "+key);
                        file_storage.remove(key);
                    }
                }
                {
                    String key = generate_key_for_new_path(index, j);
                    String new_path_string = file_storage.get(key);
                    if ( new_path_string != null)
                    {
                        if ( dbg) context.log("removed: "+key);
                        file_storage.remove(key);
                    }
                }
            }
        }
        file_storage.save_to_disk();
    }


    //**********************************************************
    public List<Undo_item> read_all_undo_items_from_disk()
    //**********************************************************
    {
        if ( dbg) context.log(("Undo_core READ"));
        Command cmd = Command.command_move;
        Status stt = Status.move_done;

        List<Undo_item> returned = new ArrayList<>();
        List<String> all_keys = file_storage.get_all_keys();
        context.log("undo properties has "+all_keys.size()+" keys");

        for ( String k : all_keys)
        {
            if ( !k.startsWith(key_base))
            {
                if ( ultra_dbg) context.log("undo properties skipping1 "+k);
                continue;
            }
            if (!k.endsWith(HOW_MANY))
            {
                if ( ultra_dbg) context.log("undo properties skipping2 "+k);
                continue;
            }
            UUID index = extract_index(k,context);
            int number_of_oan = Integer.parseInt(file_storage.get(k));
            if ( dbg) context.log("      undo item, index = "+index+" has "+number_of_oan+ " oans");
            String datetime_string = file_storage.get(generate_key_for_datetime(index));
            if ( datetime_string == null)
            {
                context.log(Logger.error+"WEIRD: datetime_string=null for: "+k);
                continue;
            }
            if ( dbg) context.log("date: "+datetime_string);
            List<Old_and_new_Path> l = new ArrayList<>();
            for (int j = 0 ;j < number_of_oan; j++)
            {
                String old_path_string = file_storage.get(generate_key_for_old_path(index,j));
                if ( old_path_string == null)
                {
                    context.log(Logger.error+"WEIRD: old_path_string=null with "+j);
                    continue;
                }
                String new_path_string = file_storage.get(generate_key_for_new_path(index,j));
                if ( new_path_string == null)
                {
                    //l.add(new Old_and_new_Path(Path.of(old_path_string),null,cmd,stt,false));
                }
                else
                {
                    l.add(new Old_and_new_Path(Path.of(old_path_string), Path.of(new_path_string), cmd, stt,false));
                }
            }
            Undo_item undo_item = new Undo_item(l,LocalDateTime.parse(datetime_string),index,context);
            if ( dbg) context.log("Got from disk: undo item:"+undo_item.to_string());
            returned.add(undo_item);
        }
        // sort most recent first
        returned.sort(Undo_item.comparator_by_date);
        if (!returned.isEmpty()) context.log("oldest undo date "+returned.getLast().time_stamp);
        if ( dbg) context.log("undo items found on disk: "+returned.size());
        if ( returned.size() > 1000)
        {
            // cleanup?
            int target_remaining = 100;

            boolean erase = Popups.popup_ask_for_confirmation(
                    "Undo list has "+returned.size()+" items!!!",
                    "Do you want to erase all items but the most recent "+target_remaining+"?",
                    context);
            if ( erase)
            {
                context.log("going to erase old undo items");
                long start = System.currentTimeMillis();
                List<Undo_item> to_be_removed = new  ArrayList<>();
                int[] days_list = {365, 120, 30, 15};
                for ( int days : days_list)
                {
                    if ( get_stuff_older_than(days, returned, to_be_removed, target_remaining))
                    {
                        break;
                    }
                }
                returned.removeAll(to_be_removed);
                for ( Undo_item undo_item : to_be_removed)
                {
                    remove_undo_item(undo_item,false);
                }

                int remaining = returned.size();
                to_be_removed.clear();
                for (int i = returned.size() - 1; i >= 0; i--)
                {
                    if ( remaining <= target_remaining) break;
                    to_be_removed.add(returned.get(i));
                    remaining--;
                }
                returned.removeAll(to_be_removed);
                for ( Undo_item undo_item : to_be_removed)
                {
                    remove_undo_item(undo_item,false);
                }

                file_storage.save_to_disk();
                context.log("removed old undo items: "+(System.currentTimeMillis()-start)+ " ms");
            }
        }
        return returned;
    }

    //**********************************************************
    private boolean get_stuff_older_than(int days, List<Undo_item> returned, List<Undo_item> to_be_removed, int remaining)
    //**********************************************************
    {
        for (int i = returned.size()-1; i > remaining; i-- )
        {
            Undo_item undo_item = returned.get(i);
            if ( LocalDateTime.now().isAfter(undo_item.time_stamp.plusDays(days)))
            {
                to_be_removed.add(undo_item);
                if ( dbg) context.log("removing old UNDO item "+undo_item.to_string());
                if( returned.size()-to_be_removed.size() == remaining) return true;
            }
        }
        return false;
    }

    //**********************************************************
    private void write_one_undo_item_to_disk(Undo_item undo_item)
    //**********************************************************
    {
        {
            String k = generate_key_for_how_many_oans(undo_item.index);
            String v = String.valueOf(undo_item.oans.size());
            file_storage.set(k, v);
            if ( dbg) context.log("       "+k+"="+v);
        }
        {
            String k = generate_key_for_datetime(undo_item.index);
            String v = undo_item.time_stamp.toString();
            file_storage.set(k, v);
            if ( dbg)  context.log("       "+k+"="+v);
        }
        int j = 0;
        if ( dbg) context.log("Undo_core WRITE "+undo_item.time_stamp.toString()+" number of oans: "+undo_item.oans.size());
        for (Old_and_new_Path oan : undo_item.oans)
        {
            {
                String key_for_old_path = generate_key_for_old_path(undo_item.index, j);
                String string_for_old_path = oan.old_Path.toAbsolutePath().toString();
                file_storage.set(key_for_old_path, string_for_old_path);
                if ( dbg) context.log("       "+key_for_old_path+"="+string_for_old_path);
            }
            if ( oan.new_Path != null)
            {
                String key_for_new_path = generate_key_for_new_path(undo_item.index, j);
                String string_for_new_path = oan.new_Path.toAbsolutePath().toString();
                file_storage.set(key_for_new_path, string_for_new_path);
                if ( dbg) context.log("       "+key_for_new_path+"="+string_for_new_path);
            }
            j++;
        }
        file_storage.save_to_disk();

    }

    //**********************************************************
    public void remove_undo_item(Undo_item undo_item, boolean and_save)
    //**********************************************************
    {
        if ( dbg) context.log("Undo_core REMOVE:"+undo_item.to_string());
        UUID index = undo_item.index;
        {
            String key = generate_key_for_how_many_oans(index);
            file_storage.remove(key);
             if ( dbg) context.log("removed "+key+" from properties");
        }
        {
            String key = generate_key_for_datetime(index);
            file_storage.remove(key);
            if ( dbg) context.log("removed "+key+" from properties");
        }
        int j = 0;
        for (Old_and_new_Path oan : undo_item.oans)
        {
            {
                String key_for_old_path = generate_key_for_old_path(index, j);
                file_storage.remove(key_for_old_path);
                if ( dbg) context.log("removed "+key_for_old_path+" from properties");
            }
            {
                String key_for_new_path = generate_key_for_new_path(index, j);
                file_storage.remove(key_for_new_path);
                if ( dbg) context.log("removed "+key_for_new_path+" from properties");
            }
            j++;
        }
        if ( and_save) file_storage.save_to_disk();
    }

    //**********************************************************
    public Undo_item get_most_recent()
    //**********************************************************
    {
        List<Undo_item> l = read_all_undo_items_from_disk();
        if ( l.isEmpty()) return  null;
        l.sort(Undo_item.comparator_by_date);
        return l.get(0);
    }

    //**********************************************************
    public void remove(String k)
    //**********************************************************
    {
        file_storage.remove(k);
    }

    //**********************************************************
    public void save_to_disk()
    //**********************************************************
    {
        file_storage.save_to_disk();
    }

    //**********************************************************
    public long size()
    //**********************************************************
    {
        return file_storage.get_all_keys().size();
    }
}
