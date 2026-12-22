// Copyright (c) 2025 Philippe Gentric
// SPDX-License-Identifier: MIT

//SOURCES ../../audio/Audio_player_FX_UI.java
package klikr.settings.boolean_features;

import javafx.application.Platform;
import klikr.settings.File_storage;
import klikr.top.External_application;
import klikr.util.Kontext;
import klikr.util.Shared_services;
import klikr.util.ui.Popups;
import klikr.settings.boolean_features.Feature;


// these are user preferences that are saved to disk

//**********************************************************
public class Booleans
//**********************************************************
{

    public static final String GOT_IT_DONT_SHOW_ME_THIS_AGAIN = "Got it ! Dont show me this again.";

    //**********************************************************
    public static void save_boolean(String s, boolean b, Kontext context)
    //**********************************************************
    {
        File_storage pm = Shared_services.main_properties();
        pm.set_and_save(s, String.valueOf(b));

    }

    // this routine default to FALSE for absent values
    //**********************************************************
    public static boolean get_boolean_defaults_to_false(String s)
    //**********************************************************
    {
        File_storage pm = Shared_services.main_properties();
        String bb = pm.get(s);
        return Boolean.parseBoolean(bb); // returns false if bb is null
    }

    //**********************************************************
    public static boolean get_boolean_defaults_to_true(String s)
    //**********************************************************
    {
        File_storage pm = Shared_services.main_properties();
        String bb = pm.get(s);
        if ( bb == null)
        {
            pm.set_and_save(s, "true");
            return true;
        }
        return Boolean.parseBoolean(bb);
    }




    private static boolean show_ffmpeg_install_warning_done = false;
    //**********************************************************
    public static void manage_show_ffmpeg_install_warning(Kontext context)
    //**********************************************************
    {
        if ( !Feature_cache.get(Feature.Show_ffmpeg_install_warning)) return;
        if ( show_ffmpeg_install_warning_done)
        {
            context.log("ffmpeg warning already shown to the user, in this session");
            return;
        }
        show_ffmpeg_install_warning_done = true;
        String msg = "Klikr uses ffmpeg to support several features, " +
                "\nlike making an animated gif icon for movies."+
                "\nffmpeg is easy and free to install (https://ffmpeg.org/)"+
                "\nOn Mac, type 'brew install ffmpeg' in a shell";

        Platform.runLater(()->{
            if ( Popups.info_popup_with_install_button(msg, GOT_IT_DONT_SHOW_ME_THIS_AGAIN, External_application.Ffmpeg, context))
            {
                Feature_cache.update_cached_boolean(Feature.Show_ffmpeg_install_warning, false,context);
            }
        });
    }

    private static boolean show_graphicsmagick_install_warning_done = false;
    //**********************************************************
    public static void manage_show_graphicsmagick_install_warning(Kontext context)
    //**********************************************************
    {
        if ( !Feature_cache.get(Feature.Show_graphicsmagick_install_warning)) return;

        if ( show_graphicsmagick_install_warning_done) return;
        show_graphicsmagick_install_warning_done = true;
        Runnable r = new Runnable() {
            @Override
            public void run() {
                String msg = "Klikr uses the gm convert utility of graphicsmagick (gm) to support some features. " +
                        "\nIt is easy and free to install (http://www.graphicsmagick.org/)" +
                        "\nOn Mac, type: 'brew install graphicsmagick' in a shell";
                if ( Popups.info_popup_with_install_button(msg,GOT_IT_DONT_SHOW_ME_THIS_AGAIN,External_application.GraphicsMagick,context))
                {
                    Feature_cache.update_cached_boolean(Feature.Show_graphicsmagick_install_warning, false,context);
                }

            }
        };
        Platform.runLater(r);
    }

    private static boolean show_muPDFtools_install_warning_done = false;
    //**********************************************************
    public static void manage_show_muPDFtools_install_warning(Kontext context)
    //**********************************************************
    {
        if ( !Feature_cache.get(Feature.Show_muPDFtools_install_warning)) return;
        if ( show_muPDFtools_install_warning_done) return;
        show_muPDFtools_install_warning_done = true;
        Runnable r = new Runnable() {
            @Override
            public void run() {
                String msg = "Klikr uses the muPDF-tools utility to support some features. " +
                        "\nIt is easy and free to install (http://www.mupdf.com/)" +
                        "\nOn Mac, type: 'brew install mupdf-tools' in a shell";
                if ( Popups.info_popup_with_install_button(msg,GOT_IT_DONT_SHOW_ME_THIS_AGAIN,External_application.MuPDF,context))
                {
                    Feature_cache.update_cached_boolean(Feature.Show_muPDFtools_install_warning, false,context);
                }

            }
        };
        Platform.runLater(r);
    }


    private static boolean show_fpcalc_install_warning_done = false;
    //**********************************************************
    public static void manage_show_fpcalc_install_warning(Kontext context)
    //**********************************************************
    {
        if ( !Feature_cache.get(Feature.Show_fpcalc_install_warning)) return;
        if ( show_fpcalc_install_warning_done) return;
        show_fpcalc_install_warning_done = true;
        Runnable r = new Runnable() {
            @Override
            public void run() {
                String msg = "Klikr uses the fpcalc utility of chromaprint for song similarity estimation. " +
                        "\nIt is easy and free to install (https://acoustid.org/chromaprint)" +
                        "\nOn Mac: use the launcher or type 'brew install chromaprint' in a shell";
                if ( Popups.info_popup_with_install_button(msg,GOT_IT_DONT_SHOW_ME_THIS_AGAIN,External_application.AcousticID_chromaprint_fpcalc,context))
                {
                    Feature_cache.update_cached_boolean(Feature.Show_fpcalc_install_warning, false,context);
                }

            }
        };
        Platform.runLater(r);
    }

    private static boolean show_imagemagick_install_warning_done = false;
    //**********************************************************
    public static void manage_show_imagemagick_install_warning(Kontext context)
    //**********************************************************
    {
        if ( !Feature_cache.get(Feature.Show_imagemagick_install_warning))return;
        if ( show_imagemagick_install_warning_done) return;
        show_imagemagick_install_warning_done = true;
        Runnable r = new Runnable() {
            @Override
            public void run() {
                String msg = "Klikr uses the convert utility of imagemagick ('magick'') to support some features. " +
                        "\nIt is easy and free to install (http://www.imagemagick.org/)" +
                        "\nOn Mac: use the launcher or type 'brew install imagemagick' in a shell";
                if ( Popups.info_popup_with_install_button(msg,GOT_IT_DONT_SHOW_ME_THIS_AGAIN,External_application.ImageMagick,context))
                {
                    Feature_cache.update_cached_boolean(Feature.Show_imagemagick_install_warning, false,context);
                }

            }
        };
        Platform.runLater(r);
    }

    private static boolean show_mediainfo_install_warning_done = false;
    //**********************************************************
    public static void manage_show_mediainfo_install_warning(Kontext context)
    //**********************************************************
    {
        if ( !Feature_cache.get(Feature.Show_mediainfo_install_warning)) return;
        if ( show_mediainfo_install_warning_done) return;
        show_mediainfo_install_warning_done = true;
        Runnable r = new Runnable() {
            @Override
            public void run() {
                String msg = "Klikr uses the convert utility of imagemagick ('magick'') to support some features. " +
                        "\nIt is easy and free to install (http://www.imagemagick.org/)" +
                        "\nOn Mac: use the launcher or type 'brew install imagemagick' in a shell";
                if ( Popups.info_popup_with_install_button(msg,GOT_IT_DONT_SHOW_ME_THIS_AGAIN,External_application.MediaInfo,context))
                {
                    Feature_cache.update_cached_boolean(Feature.Show_mediainfo_install_warning, false,context);
                }

            }
        };
        Platform.runLater(r);
    }

    private static boolean show_ytdlp_install_warning_done = false;
    //**********************************************************
    public static void manage_show_ytdlp_install_warning(Kontext context)
    //**********************************************************
    {
        if ( !Feature_cache.get(Feature.Show_ytdlp_install_warning)) return;
        if ( show_ytdlp_install_warning_done) return;
        show_ytdlp_install_warning_done = true;
        Runnable r = new Runnable() {
            @Override
            public void run() {
                String msg = "Klikr uses yt-dlp to support some features. " +
                        "\nIt is easy and free to install (https://github.com/yt-dlp/yt-dlp)" +
                        "\nOn Mac: use the launcher or type 'brew install yt-dlp' in a shell";
                if ( Popups.info_popup_with_install_button(msg,GOT_IT_DONT_SHOW_ME_THIS_AGAIN,External_application.Ytdlp,context))
                {
                    Feature_cache.update_cached_boolean(Feature.Show_ytdlp_install_warning, false,context);
                }

            }
        };
        Platform.runLater(r);
    }


}
