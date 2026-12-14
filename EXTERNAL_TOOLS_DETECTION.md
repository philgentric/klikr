# External Tools Detection in Klikr

This document summarizes the mechanism for detecting and prompting users about external system tools like mupdf-tools and GraphicsMagick.

## Overview

The Klikr application detects when required external tools are missing and notifies users with helpful installation instructions. This system prevents crashes and provides a good user experience by avoiding repeated notifications.

## Tools Covered

### MuPDF (mutool)
- Used for PDF icon generation in `Icon_factory_actor.java`
- Detection occurs during PDF processing
- Warning shown via `manage_show_muPDFtools_install_warning()`

### GraphicsMagick (gm)
- Used for EXIF metadata extraction in `Exif_stage.java` 
- Used for GIF icon resizing in `Icon_factory_actor.java`
- Warning shown via `manage_show_graphicsmagick_install_warning()`

## Detection Mechanism

1. **Command Execution**: External commands are executed using `Execute_command.execute_command_list()`
2. **Failure Detection**: If command fails, verification checks are performed
3. **Warning Trigger**: When tools are missing, appropriate warning functions are called
4. **Session Tracking**: Boolean flags prevent repeated notifications within the same application session

## User Experience Features

- **Persistent Preferences**: Users can choose "Don't show me this again" which saves their preference to disk
- **Cross-platform Instructions**: Installation commands provided for macOS, Windows, and Linux
- **Fallback Support**: Some operations have fallback mechanisms when primary tools are missing
- **No Repeated Annoyance**: Session-based tracking prevents repeated warnings

## Implementation Files

- `klikr/top/External_application.java` - Enum defining external tools and their commands
- `klikr/image_window/Exif_stage.java` - GraphicsMagick detection for EXIF operations  
- `klikr/util/icons/Icon_factory_actor.java` - MuPDF detection for PDF icon generation
- `klikr/settings/boolean_features/Booleans.java` - Warning management functions
- `klikr/settings/boolean_features/Feature_cache.java` - Session tracking of warnings

## Conclusion

The external tool detection system is comprehensive and well-implemented, covering all required tools (MuPDF and GraphicsMagick) with proper user notification and session management.