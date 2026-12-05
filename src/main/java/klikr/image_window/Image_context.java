// Copyright (c) 2025 Philippe Gentric
// SPDX-License-Identifier: MIT

//SOURCES ../experimental/fusk/Fusk_strings.java
//SOURCES ../search/Finder.java
//SOURCES ../search/Keyword_extractor.java
package klikr.image_window;

import javafx.scene.control.TextInputDialog;
import javafx.scene.image.Image;
import javafx.stage.Window;
import klikr.Klikr_application;
import klikr.util.images.Image_and_properties;
import klikr.util.images.Rotation;
import klikr.settings.String_constants;
import klikr.util.Kontext;
import klikr.util.execute.actor.Actor_engine;
import klikr.browsers.browser_core.items.Item_file_with_icon;
import klikr.browsers.browser_core.virtual_landscape.Path_comparator_source;
import klikr.path_lists.Path_list_provider;
import klikr.change.Change_gang;
import klikr.change.file_system_monitoring.File_status;
import klikr.change.file_system_monitoring.Filesystem_item_modification_watcher;
import klikr.change.file_system_monitoring.Filesystem_modification_reporter;
import klikr.change.old_and_new.Command;
import klikr.change.old_and_new.Old_and_new_Path;
import klikr.change.old_and_new.Status;
import klikr.util.images.Full_image_from_disk;
import klikr.util.images.Static_image_utilities;
import klikr.util.files_and_paths.*;
import klikr.util.images.decoding.Fast_date_from_filesystem;
import klikr.util.images.decoding.Fast_rotation_from_exif_metadata_extractor;
import klikr.util.images.rescaling.Vips_utils;
import klikr.util.jar.Jar_utils;
import klikr.look.Look_and_feel_manager;
import klikr.search.Finder;
import klikr.search.Keyword_extractor;
import klikr.util.images.rescaling.Image_rescaling_filter;
import klikr.util.ui.Jfx_batch_injector;
import klikr.util.log.Logger;
import klikr.util.execute.System_open_actor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

//**********************************************************
public class Image_context
//**********************************************************
{
    public static final boolean dbg = false;
    public static final String DELAY = "Delay: ";

    public final Kontext context;
    public final Path previous_path;
    public final Path path;
    public final Image image;
    private Rotation rotation = null;
    double zoom_factor = 1.0;
    public boolean image_is_damaged;
    public String title="";
    public final FileTime creation_time;

    //**********************************************************
    public static Optional<Image_context> build_Image_context(
            Path path,
            Image_rescaling_filter rescaler,
            double w,
            double h,
            Kontext context)//, Image_window image_window)
    //**********************************************************
    {
       if ( rescaler == Image_rescaling_filter.Native)
       {
           //logger_.log("default (javafx ImageView) rescaler used for :"+path);
           // the image returned is full scale, it will be automagically
           // scaled (down typically) by javafx ImageView
           return get_Image_context(path, context);

       }
       else
       {
           context.log("VIPS "+rescaler+" rescaler used for :"+path);
           // the image returned is rescaled using VIPS-lib,
           // to the target scene dimensions
           // with the specified filter aka 'rescaler'
           return get_Image_context_with_alternate_rescaler(
                   path,
                   rescaler,
                   w,
                   h,
                   context);
       }
    }




    //**********************************************************
    public static Optional<Image_context> get_Image_context(Path path, Kontext context)
    //**********************************************************
    {
        if ( !Files.exists(path))
        {
            return Optional.empty();
        }
        Image_and_properties iap = Full_image_from_disk.load_native_resolution_image_from_disk(path, true, context);
        if (iap == null) return Optional.empty();
        Image local_image = iap.image();
        if ( local_image.isError())
        {
            Image broken = Jar_utils.get_broken_icon(300,context.logger());
            if ( broken == null) return Optional.empty();
            return Optional.of(new Image_context(path,path,broken,context));
        }

        return Optional.of(new Image_context(path, path, local_image,context));
    }


    //**********************************************************
    public Image_context(Path current_path,Path previous_path_, Image image_, Kontext context)
    //**********************************************************
    {
        this.context = context;
        path = current_path;
        previous_path = previous_path_;
        image = image_;


        creation_time = Fast_date_from_filesystem.get_date(current_path,context);
        if ( dbg)
        {
            if ( path ==null)
            {
                context.log("null path, image loaded:"+image.getWidth()+"x"+image.getHeight());
            }
            else
            {
                context.log("image loaded:"+ path.getFileName()+" "+image.getWidth()+"x"+image.getHeight());
            }

        }
    }
    //**********************************************************
    public Image_context(Image im_,  Kontext context)
    //**********************************************************
    {
        this.context = context;
        image = im_;
        path = null;
        previous_path = null;
        creation_time = null;
    }

    //**********************************************************
    public static String get_full_path(Path f)
    //**********************************************************
    {
        return f.toAbsolutePath().toString();
    }

    //**********************************************************
    public static Function<Image_context, Long> size_F()
    //**********************************************************
    {
        return ic -> 700L; // super rough estimate ;-)
    }


    //**********************************************************
    public Rotation get_rotation()
    //**********************************************************
    {
        if ( rotation != null) return rotation;
        rotation = Fast_rotation_from_exif_metadata_extractor.get_rotation(path, true, context);
        if (dbg) context.log("get_rotation, ROTATION = "+rotation);
        return rotation;
    }


    //**********************************************************
    public String get_image_name()
    //**********************************************************
    {
        if ( path == null) return "no file";
        return path.getFileName().toString();
    }



    //**********************************************************
    double get_animated_gif_delay()
    //**********************************************************
    {
        StringBuilder sb = Exif_stage.get_graphicsmagick_info(path,context);
        String s = sb.toString();

        String[] lines = s.split("\\R");
        for (String line : lines) {
            line = line.trim();
            context.log("line ->"+line+"<-");
            if (line.startsWith(DELAY)) {
                String delayValue = line.substring(DELAY.length()).trim(); // extract the value after "Delay: "
                context.log(DELAY + delayValue);
                double delay = Double.parseDouble(delayValue);
                context.log(DELAY + delay);
                return delay;
            }
        }
        context.log("no delay found, assuming 10");
        return 10;
    }



    //**********************************************************
    void open()
    //**********************************************************
    {
        //context.log("asking desktop to EDIT: " + path.getFileName());
        context.log("asking desktop to open: " + path.getFileName());
        //try
        {
            System_open_actor.open_with_registered_application(path,  context);

            // dont use this, it is AWT
            //Desktop desktop = Desktop.getDesktop();
            //desktop.edit(path.toFile());

            // we want the UI to refresh if the file is modified
            // we do not know when the edition will end so we need to start a watcher
            // with a 10 minute timer

            Filesystem_modification_reporter reporter = () -> {
                List<Old_and_new_Path> oanps = new ArrayList<>();
                Command cmd = Command.command_edit;
                Old_and_new_Path oan = new Old_and_new_Path(path, path, cmd, Status.edition_requested, false);
                oanps.add(oan);
                Change_gang.report_changes(oanps, context.owner());
            };
            Filesystem_item_modification_watcher ephemeral_filesystem_item_modification_watcher = new Filesystem_item_modification_watcher();
            // will die after 10 minutes
            if ( ephemeral_filesystem_item_modification_watcher.init(path,reporter,false,10, context) != File_status.OK)
            {
                context.log("Warning: cannot start monitoring: "+path);
            }
        }
        /*catch (IOException e)
        {
            context.log_stack_trace(e.toString());
        }*/
    }

    //**********************************************************
    void open_with_registered_application(Kontext context)
    //**********************************************************
    {
        System_open_actor.open_with_registered_application(path,context);

            // we want the UI to refresh if the file is modified
            // we do not know when the edition will end so we need to start a watcher
            // with a 10 minute timer

            Filesystem_modification_reporter reporter = () -> {
                List<Old_and_new_Path> oanps = new ArrayList<>();
                Command cmd = Command.command_edit;
                Old_and_new_Path oan = new Old_and_new_Path(path, path, cmd, Status.edition_requested, false);
                oanps.add(oan);
                Change_gang.report_changes(oanps,context.owner());
            };
            Filesystem_item_modification_watcher ephemeral_filesystem_item_modification_watcher = new Filesystem_item_modification_watcher();
            // will die after 10 minutes
            if ( ephemeral_filesystem_item_modification_watcher.init(path,reporter,false,10,context) != File_status.OK)
            {
                context.log("Warning: cannot start monitoring: "+path);
            }

    }



/*
    //**********************************************************
    void change_zoom_factor(Image_window image_window, double mul)
    //**********************************************************
    {
        //image_window.mouse_handling_for_image_window.set_mouse_mode(image_window, Mouse_mode.pix_for_pix);
        double image_width = image.getWidth();
        double image_height = image.getHeight();


        zoom_factor /= mul;
        context.log("mul="+mul+" => new zoom_factor="+zoom_factor);

        double image_width2 = image_width*zoom_factor;
        double window_width = image_window.the_Scene.getWidth();
        if ( image_width2 < window_width)
        {
            context.log("image_width2 too small");
            image_width2 = window_width;
        }
        double min_x = (image_width-image_width2);
        if ( min_x < 0)
        {
            context.log("min_x too small");
            min_x = 0;
        }


        double image_height2 = image_height*zoom_factor;
        double window_height = image_window.the_Scene.getHeight();
        if ( image_height2 < window_height)
        {
            context.log("image_height2 too small");
            image_height2 = window_height;
        }
        double min_y = (image_height-image_height2);
        if ( min_y < 0)
        {
            context.log("min_y too small");
            min_y = 0;
        }


        context.log("rectangle = "+min_x+", "+min_y+", "+image_width2+", "+image_height2);
        Rectangle2D r = new Rectangle2D(min_x, min_y,image_width2 , image_height2);
        the_image_view.setViewport(r);
    }
*/


    //**********************************************************
    void search_using_keywords_from_the_name(Path_list_provider path_list_provider, Path_comparator_source path_comparator_source)
    //**********************************************************
    {
        if(dbg) context.log("Image_context search_using_keywords_from_the_name");
        Keyword_extractor ke = new Keyword_extractor(context.logger(), List.of());
        Set<String> keywords_set = ke.extract_keywords_from_file_and_dir_names(path);
        if (keywords_set == null) {
            context.log(Logger.error+"FATAL null keywords ??? ");
            return;
        }
        //String extension = Extensions.get_extension(path.getFileName().toString());
        if (keywords_set.isEmpty())
        {
            // this happens when the image name does not contain text at all
            keywords_set.add(path.getFileName().toString());
            //context.log(Logger.error+"FATAL no keywords ??? ");
            return;
        }
        List<String> keywords = new ArrayList<>();
        for (String k : keywords_set) {
            keywords.add(k.toLowerCase());
        }

        context.log("---- Going to search for keywords: -------");
        for (String s : keywords) {
            context.log("->" + s + "<-");
        }
        context.log("------------------------------------------");

        Finder.find(
                Klikr_application.application,
                path_list_provider,
                path_comparator_source,
                keywords,null,true,context);
    }



    List<String> given_keywords = new ArrayList<>();
    //**********************************************************
    void search_using_keywords_given_by_the_user(
            Path_list_provider path_list_provider,
            Path_comparator_source path_comparator_source,
            boolean search_only_for_images)
    //**********************************************************
    {
        context.log("find()");
        ask_user_and_find( path_list_provider, path_comparator_source,given_keywords, search_only_for_images,context);
    }


    //**********************************************************
    public static void ask_user_and_find(
            Path_list_provider path_list_provider,
            Path_comparator_source path_comparator_source,
            List<String> keywords,
            boolean search_only_for_images,
            Kontext context
    )
    //**********************************************************
    {
        context.log("ask_user_and_find()");

        Jfx_batch_injector.inject( () -> {
            StringBuilder ttt = new StringBuilder();
            for (String ss : keywords) ttt.append(ss).append(" ");
            TextInputDialog dialog = new TextInputDialog(ttt.toString());
            Look_and_feel_manager.set_dialog_look(dialog,context.logger());
            dialog.initOwner(context.owner());
            dialog.setTitle("Keywords");
            dialog.setHeaderText("Enter your keywords, separated by space");
            dialog.setContentText("Keywords:");

            //context.log("dialog !");
            String extension = "";
            Optional<String> op = dialog.showAndWait();
            if (op.isPresent())
            {
                String result = op.get();
                if ( result.contains("."))
                {
                    extension = Extensions.get_extension(result);
                    result = Extensions.get_base_name(result);
                }
                String[] splited = result.split("\\s+");// split by any space
                if ( splited.length > 0)
                {
                    keywords.clear();
                    for (String s : splited)
                    {
                        String local = s.toLowerCase();
                        if ( keywords.contains(local)) continue;
                        keywords.add(s);
                    }

                    Finder.find(
                            Klikr_application.application,
                            path_list_provider,
                            path_comparator_source,
                            keywords,
                            extension,
                            search_only_for_images,context);
                }
            }

        },context);
    }

    /*
    public void finder_shutdown()
    {
        if (finder_for_k != null) finder_for_k.shutdown();
    }
    */



    //**********************************************************
    boolean copy(
            Path_list_provider path_list_provider,
            Path_comparator_source path_comparator_source,
            Runnable after,
            Window owner)
    //**********************************************************
    {
        // to get a good (long) prefix, add 2 levels of folders names
        // since a copy is usually moved afterward
        // and you  want to get a good name for the copy

        String prefix = "";
        if ( path.getParent() != null)
        {
            prefix = path.getParent().getFileName()+"_";
            if ( prefix.startsWith(".")) prefix = prefix.substring(1); // avoid to make hidden files in hidden folders
            if (path.getParent().getParent() != null)
            {
                prefix = path.getParent().getParent().getFileName()+"_"+prefix;
            }
        }
        if (path.getFileName().toString().startsWith(prefix)) prefix = ""; // no "recursive" prefix_prefix_prefix ... !!!
        context.log("Image_context COPY prefix ="+prefix);

        Path new_path = null;
        for (int i = 0; i < 40000; i++)
        {

            new_path = Moving_files.generate_new_candidate_name_special(path,prefix,i, context.logger());
            if (!Files.exists(new_path))
            {
                context.log("new_path ->" + new_path+"<- does not exist");
                break;
            }
            else
            {
                context.log("new_path" + new_path+" exists, retrying");
            }
        }
        if (new_path == null)
        {
            context.log("copy failed: could not create new unused name for" + path.getFileName());
            return false;
        }
        context.log("copy:" + path.getFileName()+ " copy name= "+new_path);

        try
        {
            Files.copy(path, new_path);
        } catch (IOException e)
        {
            context.log("copy failed: could not create new file for: " + path.getFileName() + ", Exception:" + e);
            return false;
        }
        Actor_engine.execute(after,"Copy image", context.logger());
        //Popups.popup_text(My_I18n.get_I18n_string("Copy_done",logger),My_I18n.get_I18n_string("New_name",logger)+new_path.getFileName().toString(),false);
        List<Old_and_new_Path> l = new ArrayList<>();
        l.add(new Old_and_new_Path(
                path,
                new_path,
                Command.command_copy,
                Status.copy_done,false));
        Change_gang.report_changes(l,owner);

        Item_file_with_icon.open_an_image(
                path_list_provider,
                path_comparator_source,
                new_path,
                context);
        //Image_window orphan = Image_window.get_Image_window(b,new_path, logger);
        return true;
    }




    //**********************************************************
    public Optional<Image_context> rename_file_for_an_image_window(Image_window image_window)
    //**********************************************************
    {
        Path new_path =  Static_files_and_paths_utilities.ask_user_for_new_file_name(path,context);
        if ( new_path == null) return Optional.empty();
        return image_window.change_name_of_file(new_path);
    }

    //**********************************************************
    Optional<Image_context> ultim(Image_window image_stage)
    //**********************************************************
    {
        String old_file_name = path.getFileName().toString().toLowerCase();
        if (old_file_name.contains(String_constants.ULTIM))
        {
            context.log("no vote, name already contains " + String_constants.ULTIM);
            return Optional.empty();
        }

        Path new_path = Moving_files.generate_new_candidate_name(path,"", String_constants.ULTIM, context.logger());
        return image_stage.change_name_of_file(new_path);
    }

    //**********************************************************
    public static Optional<Image_context> get_Image_context_with_alternate_rescaler(
            Path path_,
            Image_rescaling_filter filter,
            double window_width,
            double window_height,
            Kontext context)
    //**********************************************************
    {
        if (!Files.exists(path_)) return Optional.empty();
        Image_and_properties iap = Full_image_from_disk.load_native_resolution_image_from_disk(path_, true, context);
        if (iap == null) return Optional.empty();
        Image local_image = iap.image();
        if (local_image.isError()) {
            Image broken = Jar_utils.get_broken_icon(300, context.logger());
            return Optional.of(new Image_context(path_, path_, broken, context));
        }
        context.log("using alternate rescaling : "+filter.name());

        double width_ratio = window_width/local_image.getWidth();
        double height_ratio = window_height/local_image.getHeight();
        double scale = width_ratio;
        if ( width_ratio > height_ratio)
        {
            scale = height_ratio;
        }
        Image resized_image = Vips_utils.resize(local_image, scale,filter, context);
        if ( resized_image == null) return Optional.empty();
/*
        int h = 10000;
        int w = 10000;
        WritableImage writable_image = new WritableImage(w,h);
        PixelWriter pixel_writer = writable_image.getPixelWriter();
        for ( int y = 0; y < h ; y++)
        {
            for ( int x = 0; x < w/2; x+=3)
            {
                int r = 0;
                int g = 0;
                int b = 0;
                Color color = Color.rgb(r,g,b);
                pixel_writer.setColor(x,y,color);
                r = 255;
                g = 255;
                b = 255;
                color = Color.rgb(r,g,b);
                pixel_writer.setColor(x+1,y,color);
                r = 255;
                g = 255;
                b = 255;
                color = Color.rgb(r,g,b);
                pixel_writer.setColor(x+2,y,color);
            }
        }
        write_png_to_disk(writable_image,new File("fgfgfgf.png"),"wow",logger_);
*/



        return Optional.of(new Image_context(path_, path_, resized_image, context));
    }
/*
    //**********************************************************
    public static Image transform_with_alternate_rescaler(
            Image input,
            double scale,
            Image_rescaling_filter filter,
            Logger logger)
    //**********************************************************
    {
        return Vips_utils.resize(input,scale,filter,logger);
    }

    // this is obsolete, the new awy is to leverage VIPS
    //**********************************************************
    public static WritableImage transform_with_alternate_rescaler_old(
            Image input,
            int window_width,
            int window_height,
            Logger logger)
    //**********************************************************
    {
        // we want the image to 'fit' in the window
        // let us look at the aspect ratios to see which constraint is the most demanding
        // is it window_width or window_height?

        double width_ratio = (double)window_width/input.getWidth();
        double height_ratio = (double)window_height/input.getHeight();
        double scale = width_ratio;
        if ( width_ratio > height_ratio)
        {
            scale = height_ratio;
        }
        int target_width = (int) (input.getWidth() * scale);
        logger.log("target_width=" + target_width);

        int source_image_width = (int) input.getWidth();
        int source_image_height = (int) input.getHeight();
        logger.log("source_image_width=" + source_image_width);
        logger.log("source_image_height=" + source_image_height);

        double scaleX = (double) target_width / (double) source_image_width;
        int target_height = (int) ((double) source_image_height * scaleX);
        logger.log("target_height=" + target_height);

        double scaleY = (double) target_height / (double) source_image_height;
        logger.log("scaleX=" + scaleX);
        logger.log("scaleY=" + scaleY);

        double ratioX = (double) source_image_width / target_width;
        double ratioY = (double) source_image_height / target_height;
        logger.log("ratioX=" + ratioX);
        logger.log("ratioY=" + ratioY);

        WritableImage output = new WritableImage(target_width, target_height);

        PixelReader reader = input.getPixelReader();
        if (reader == null) {
            logger.log("FATAL: cannot get a PixelReader, wrong image format?");
            return null;
        }
        PixelWriter writer = output.getPixelWriter();

        final boolean bicubic = false;
        if ( bicubic)
        {
            bicubic(source_image_width, source_image_height,
                    target_width, target_height,
                    ratioX, ratioY,
                    reader, writer);
        }
        else
        {
            lanczos_resize(source_image_width, source_image_height,
                    target_width, target_height,
                    ratioX, ratioY,
                    1.0,
                    reader, writer);
        }

        return output;
    }


    static class Pixel {
        int red;
        int green;
        int blue;
        int opacity;

        Pixel(int red, int green, int blue, int opacity) {
            this.red = red;
            this.green = green;
            this.blue = blue;
            this.opacity = opacity;

        }
    }

    static Pixel[] alloc_pixels(int w, int h) {
        Pixel[] returned = new Pixel[w * h];
        int index = 0;
        for (int X = 0; X < w; X++) {
            for (int Y = 0; Y < h; Y++) {
                returned[index++] = new Pixel(0, 0, 0, 0);
            }
        }
        return returned;
    }

    static Pixel[] AcquireImagePixels(PixelReader reader, int x_, int y_, int w_, int h_) {
        Pixel[] returned = new Pixel[w_ * h_];
        int index = 0;
        for (int xx = x_; xx < x_+w_; xx++) {
            for (int yy = y_; yy < y_+h_; yy++) {
                int argb = reader.getArgb(xx, yy);
                // extract red:
                int alpha = (argb >> 24) & 0xFF;
                int opacity = 255 - alpha;
                int red = (argb >> 16) & 0xFF;
                int green = (argb >> 8) & 0xFF;
                int blue = argb & 0xFF;
                returned[index++] = new Pixel(red, green, blue, opacity);
            }
        }
        return returned;
    }

    public static int RoundDoubleToQuantum(double value) {
        int quantum = (int) Math.round(value);
        if (quantum < 0) return 0;
        if (quantum > 255) return 255;
        return quantum;
    }

    static final int TransparentOpacity = 24;
    static final double MagickEpsilon = 1.0e-12;


    static boolean HorizontalFilter(PixelReader reader, PixelWriter writer,
                                    int target_width, int target_height,
                                    int source_image_width, int source_image_height,
                                    double x_factor, double y_factor,
                                    double blur, int span, long quantum[])
    {
        double[] contribution_pixel = new double[128];
        double[] contribution_weight = new double[128];
        double scale = blur * Math.max(1.0 / x_factor, 1.0);
        double support = scale * 3.0; // support for lanczos is 3.0
        scale = 1.0 / scale;
        for (int x = 0; x < target_width; x++)
        {
            double center = (x + 0.5) / x_factor;
            long start = (long) Math.max(center - support + 0.5, 0);
            long stop = (long) Math.min(center + support + 0.5, source_image_width);
            double density = 0.0;
            int n;
            for (n = 0; n < (stop - start); n++) {
                contribution_pixel[n] = start + n;
                contribution_weight[n] = Lanczos(scale * (start + n - center + 0.5));
                density += contribution_weight[n];
            }
            if ((density != 0.0) && (density != 1.0)) {
                density = 1.0 / density;
                for (int i = 0; i < n; i++)
                    contribution_weight[i] *= density;
            }

            Pixel[] q = alloc_pixels(1, target_height);

            Pixel[] p = AcquireImagePixels(
                    reader,
                    (int) contribution_pixel[0], //x
                    0, //y
                    (int) (contribution_pixel[n - 1] - contribution_pixel[0] + 1), // w
                    source_image_height // h
            );

            Pixel zero = new Pixel(0, 0, 0, 0);
            Pixel pixel = zero;
            for (int y = 0; y < target_height; y++)
            {
                double normalize = 0.0;
                for (int i = 0; i < n; i++)
                {
                    int j = (int) (y * (contribution_pixel[n - 1] - contribution_pixel[0] + 1) +
                            (contribution_pixel[i] - contribution_pixel[0]));
                    double weight = contribution_weight[i];
                    double transparency_coeff = weight * (1 - ((double) p[j].opacity / TransparentOpacity));
                    pixel.red += transparency_coeff * p[j].red;
                    pixel.green += transparency_coeff * p[j].green;
                    pixel.blue += transparency_coeff * p[j].blue;
                    pixel.opacity += weight * p[j].opacity;
                    normalize += transparency_coeff;
                }
                normalize = 1.0 / (Math.abs(normalize) <= MagickEpsilon ? 1.0 : normalize);
                pixel.red *= normalize;
                pixel.green *= normalize;
                pixel.blue *= normalize;
                q[y].red = RoundDoubleToQuantum(pixel.red);
                q[y].green = RoundDoubleToQuantum(pixel.green);
                q[y].blue = RoundDoubleToQuantum(pixel.blue);
                q[y].opacity = RoundDoubleToQuantum(pixel.opacity);

                int alpha = 0;//255 - (q[y].opacity & 0xFF);
                int argb = ((alpha & 0xFF) << 24) |
                        ((q[y].red & 0xFF) << 16) |
                        ((q[y].green & 0xFF) << 8) |
                        (q[y].blue & 0xFF);
                writer.setArgb(x, y, argb);
                System.out.println(""+x+" "+y+" "+argb);
            }
            quantum[0] = quantum[0] + 1;
        }
        return true;
    }


    static boolean VerticalFilter(PixelReader reader, PixelWriter writer,
                                        int target_width, int target_height,
                                        int source_image_width, int source_image_height,
                                        double x_factor, double y_factor,
                                        double blur, int span,long quantum[])
    {
        double[] contribution_pixel = new double[128];
        double[] contribution_weight = new double[128];
        double scale=blur*Math.max(1.0/y_factor,1.0);
        double support=scale*3.0; // support for lanczos is 3.0
        scale=1.0/scale;
        for (int y=0; y < target_height; y++)
        {
            double center= (y+0.5)/y_factor;
            long start=(long) Math.max(center-support+0.5,0);
            long stop=(long) Math.min(center+support+0.5,source_image_height);
            double density=0.0;
            int n;
            for ( n=0; n < (stop-start); n++)
            {
                contribution_pixel[n]=start+n;
                contribution_weight[n]=Lanczos(scale*(start+n-center+0.5));
                density+=contribution_weight[n];
            }
            if ((density != 0.0) && (density != 1.0))
            {
                density = 1.0 / density;
                for (int i = 0; i < n; i++)
                {
                    contribution_weight[i] *= density;
                }
            }

            Pixel[] q = alloc_pixels(target_width,1);

            Pixel[] p = AcquireImagePixels(
                    reader,
                    0, // x
                    (int)contribution_pixel[0], //y
                    source_image_width, //w
                    (int)(contribution_pixel[n-1]-contribution_pixel[0]+1) // h
                );

            Pixel zero = new Pixel(0,0,0,0);
            Pixel pixel = zero;
            for (int x=0; x <  target_width; y++)
            {
                double normalize=0.0;
                for (int i=0; i < n; i++)
                {
                    int j= (int) (x + (contribution_pixel[i]-contribution_pixel[0])*source_image_width);
                    double weight=contribution_weight[i];
                    double transparency_coeff = weight * (1 - ((double) p[j].opacity/TransparentOpacity));
                    pixel.red+=transparency_coeff*p[j].red;
                    pixel.green+=transparency_coeff*p[j].green;
                    pixel.blue+=transparency_coeff*p[j].blue;
                    pixel.opacity+=weight*p[j].opacity;
                    normalize += transparency_coeff;
                }
                normalize = 1.0 / (Math.abs(normalize) <= MagickEpsilon ? 1.0 : normalize);
                pixel.red *= normalize;
                pixel.green *= normalize;
                pixel.blue *= normalize;
                q[x].red=RoundDoubleToQuantum(pixel.red);
                q[x].green=RoundDoubleToQuantum(pixel.green);
                q[x].blue=RoundDoubleToQuantum(pixel.blue);
                q[x].opacity=RoundDoubleToQuantum(pixel.opacity);

                int alpha = 255 - (q[y].opacity & 0xFF);
                int argb = ((alpha & 0xFF) << 24) |
                        ((q[y].red & 0xFF) << 16) |
                        ((q[y].green & 0xFF) << 8) |
                        (q[y].blue & 0xFF);
                writer.setArgb(x, y, argb);
            }
            quantum[0] = quantum[0]+1;
        }
        return true;
    }


    static double Sinc( double x)
    {
        if (x == 0.0)
            return(1.0);
        return(sin(Math.PI*x)/(Math.PI*x));
    }

    static double Lanczos( double x)
    {
        if (x < -3.0)
            return(0.0);
        if (x < 0.0)
            return(Sinc(-x)*Sinc(-x/3.0));
        if (x < 3.0)
            return(Sinc(x)*Sinc(x/3.0));
        return(0.0);
    }

    private static boolean lanczos_resize(int source_image_width, int source_image_height,
                                       int target_width, int target_height,
                                       double ratioX, double ratioY,
                                       double blur,// nop is 1.0, blur > 1.0 ==> softer, blur < 1.0 ==> sharper
                                       PixelReader reader, PixelWriter writer)
    {

        double x_factor=(double) target_width/source_image_width;
        double y_factor=(double) target_height/source_image_height;

        double x_support=blur*Math.max(1.0/x_factor,1.0)*3.0;
        double y_support=blur*Math.max(1.0/y_factor,1.0)*3.0;
        double support=Math.max(x_support,y_support);
        if (support < 3.0) support=3.0;

        long[] quantum= {0};
        int span=source_image_width+target_height;
        boolean status=HorizontalFilter(
                reader,writer,
                target_width,target_height,
                source_image_width, source_image_height,
                x_factor, y_factor,
                blur,
                span,
                quantum);

         System.out.println("lanczos_resize done, quantum= "+quantum[0]);
        return status;
    }



    //**********************************************************
    private static void bicubic(int source_image_width, int source_image_height,
                                int target_width, int target_height,
                                double ratioX, double ratioY,
                                PixelReader reader, PixelWriter writer)
    //**********************************************************
    {
        for (int j = 0; j < target_height; j++)
        {
            double y = j * ratioY;
            int yInt = (int) y;
            double yFrac = y - yInt;
            for (int i = 0; i < target_width; i++)
            {
                double x = i * ratioX;
                int xInt = (int)x;
                double xFrac = x - xInt;
                double aAcc = 0, rAcc = 0, gAcc = 0, bAcc = 0;
                double weightSum = 0;

                // Loop through the 4x4 neighborhood
                for (int m = -1; m <= 2; m++)
                {
                    int sampleY = clamp(yInt + m, 0, source_image_height - 1);
                    double wy = cubic(m - yFrac);
                    for (int n = -1; n <= 2; n++)
                    {
                        int sampleX = clamp(xInt + n, 0, source_image_width - 1);
                        double wx = cubic(n - xFrac);
                        double w = wx * wy;
                        int argb = reader.getArgb(sampleX, sampleY);
                        aAcc += ((argb >> 24) & 0xFF) * w;
                        rAcc += ((argb >> 16) & 0xFF) * w;
                        gAcc += ((argb >> 8)  & 0xFF) * w;
                        bAcc += (argb & 0xFF) * w;
                        weightSum += w;
                    }
                }
                int a = clamp((int) Math.round(aAcc / weightSum), 0, 255);
                int r = clamp((int) Math.round(rAcc / weightSum), 0, 255);
                int g = clamp((int) Math.round(gAcc / weightSum), 0, 255);
                int b = clamp((int) Math.round(bAcc / weightSum), 0, 255);
                int argb = (a << 24) | (r << 16) | (g << 8) | b;
                writer.setArgb(i, j, argb);
            }


        }
    }

    //**********************************************************
    private static int clamp(int val, int min, int max)
    //**********************************************************
    {
        return Math.max(min, Math.min(val, max));
    }

    // Cubic interpolation kernel function with a = -0.5
    //**********************************************************
    private static double cubic(double x)
    //**********************************************************
    {
        double a = -0.5;
        x = Math.abs(x);
        if (x <= 1.0)
        {
            return (a + 2) * Math.pow(x, 3) - (a + 3) * Math.pow(x, 2) + 1;
        }
        else if (x < 2.0)
        {
            return a * Math.pow(x, 3) - 5 * a * Math.pow(x, 2) + 8 * a * x - 4 * a;
        }
        else
        {
            return 0.0;
        }
    }

    public boolean use_FFM()
    {
        // Load the GraphicsMagick shared library
        Linker linker = Linker.nativeLinker();
        SymbolLookup lookup = SymbolLookup.libraryLookup("GraphicsMagickWand", Arena.global());

        // Find essential functions
        MethodHandle genesis = linker.downcallHandle(
                lookup.find("MagickWandGenesis").get(),
                FunctionDescriptor.ofVoid()
        );
        MethodHandle terminus = linker.downcallHandle(
                lookup.find("MagickWandTerminus").get(),
                FunctionDescriptor.ofVoid()
        );
        MethodHandle newWand = linker.downcallHandle(
                lookup.find("NewMagickWand").get(),
                FunctionDescriptor.of(ADDRESS)
        );
        MethodHandle readImage = linker.downcallHandle(
                lookup.find("MagickReadImage").get(),
                FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS, ADDRESS)
        );
        MethodHandle resizeImage = linker.downcallHandle(
                lookup.find("MagickResizeImage").get(),
                FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS, JAVA_LONG, JAVA_LONG, JAVA_INT, JAVA_DOUBLE)
        );
        MethodHandle writeImage = linker.downcallHandle(
                lookup.find("MagickWriteImage").get(),
                FunctionDescriptor.of(JAVA_BOOLEAN, ADDRESS, ADDRESS)
        );

        // Initialize GraphicsMagick
        try {
            genesis.invoke();
        } catch (Throwable e) {
            System.out.println(e);
            return false;
        }
        System.out.println("init OK");

        try (Arena arena = Arena.ofConfined()) {
            // Create a new MagickWand
            MemorySegment wand = null;
            try {
                wand = (MemorySegment) newWand.invoke();
            } catch (Throwable e) {
                System.out.println(e);
                return false;
            }

            // Read input image
            MemorySegment inputPath = arena.allocateFrom("input.jpg");
            try {
                readImage.invoke(wand, inputPath);
            } catch (Throwable e) {
                System.out.println(e);
                return false;            }
            System.out.println("read OK");

            // Apply Lanczos filter (filter constant = 22)
            int LanczosFilter = 22;
            long newWidth = 800, newHeight = 600;
            double blur = 1.0;

            try {
                resizeImage.invoke(wand, newWidth, newHeight, LanczosFilter, blur);
            } catch (Throwable e) {
                System.out.println(e);
                return false;            }

            System.out.println("resize OK");

            // Write output image
            MemorySegment outputPath = arena.allocateFrom("output.jpg");
            try {
                writeImage.invoke(wand, outputPath);
            } catch (Throwable e) {
                System.out.println(e);
                return false;
            }

            System.out.println("resize OK");

        }

        // Cleanup
        try {
            terminus.invoke();
        } catch (Throwable e) {
            System.out.println(e);
            return false;
        }


        return true;
    }
*/
}
