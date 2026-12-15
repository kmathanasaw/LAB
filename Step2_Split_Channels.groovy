
/*
 * STEP 2 - SPLIT MULTICHANNEL TIFFS INTO INDIVIDUAL CHANNELS
 *
 * Run after Step 1 has exported the multichannel TIFF files.
 * This script ONLY splits and organizes images. It does not analyze them.
 *
 * Output for each channel:
 *   original/             untouched split channel at original bit depth
 *   ready_for_analysis/   8-bit grayscale working copy
 *
 * ready_for_analysis images are automatically converted to 8-bit
 * grayscale during export.
 *
 * After this script finishes, open ready_for_analysis images in Fiji,
 * perform your usual lasso + Process > Math > Subtract workflow,
 * and SAVE the corrected image.
 *
 * Step 3 reads only ready_for_analysis.
 */

import ij.IJ
import ij.ImagePlus
import ij.gui.Roi
import ij.io.RoiEncoder
import ij.process.ByteProcessor
import ij.process.ColorProcessor
import ij.process.ImageProcessor


// ---------------- SETTINGS ----------------

OUTPUT_FOLDER = "E:/VA Chronic stress GluN1 + psd95 staining/PFC analysis"

// IMPORTANT: Must exactly match the folder where Step 1 exported TIFFs.
EXPORT_SUBFOLDER = "Multichannel Tiffs"

ORIGINAL_SUBFOLDER = "original"
READY_SUBFOLDER = "ready_for_analysis"

// Channels to split and their names.
CHANNELS = [
    [ number: 1, name: "GluN1" ],
    [ number: 2, name: "PSD95" ]
]

OUTLINE_NAME = "QuPath annotation"

// Image calibration
PIXEL_WIDTH = 0.137
PIXEL_HEIGHT = 0.137
SPATIAL_UNIT = "um"


// ---------------- MAIN PROGRAM ----------------

exportFolder = new File(OUTPUT_FOLDER, EXPORT_SUBFOLDER)

if (!exportFolder.exists()) {
    throw new IllegalArgumentException(
        "Could not find exported TIFF folder: " + exportFolder
    )
}

def mergedTiffs = listTiffs(exportFolder)

println "\n===== STEP 2: splitting ${mergedTiffs.size()} multichannel TIFF(s) ====="

if (mergedTiffs.isEmpty()) {
    println "No TIFF files found. Check OUTPUT_FOLDER and EXPORT_SUBFOLDER."
}

for (tiff in mergedTiffs) {
    splitOneTiff(tiff)
}

println "\nSTEP 2 DONE. Split images are in: " + OUTPUT_FOLDER


// ---------------- SPLIT ONE TIFF ----------------

def splitOneTiff(File tiffFile) {

    def imageName = stripTiffExtension(tiffFile.getName())

    ImagePlus image = IJ.openImage(tiffFile.getAbsolutePath())

    if (image == null) {
        println "ERROR: could not open " + tiffFile
        return
    }

    // Preserve QuPath annotation boundary, if present.
    Roi outline = findAnnotationOutline(image, imageName)

    boolean isColourPhoto = (image.getBitDepth() == 24)
    int channelCount = isColourPhoto ? 3 : image.getNChannels()


    // ---------------- PROCESS CHANNELS ----------------

    for (channel in CHANNELS) {

        if (channel.number > channelCount) {
            println "WARNING: " + imageName + " has only " +
                    channelCount + " channel(s); skipping " +
                    channel.name
            continue
        }

        ImageProcessor originalPixels


        // -----------------------------------------
        // EXTRACT CHANNEL
        // -----------------------------------------

        if (isColourPhoto) {

            int total = image.getWidth() * image.getHeight()

            byte[] r = new byte[total]
            byte[] g = new byte[total]
            byte[] b = new byte[total]

            ((ColorProcessor) image.getProcessor()).getRGB(r, g, b)

            // Extract selected RGB component as grayscale.
            originalPixels = new ByteProcessor(
                image.getWidth(),
                image.getHeight(),
                [r, g, b][channel.number - 1]
            )

        } else {

            image.setPosition(channel.number, 1, 1)

            originalPixels = image.getStack()
                .getProcessor(
                    image.getStackIndex(channel.number, 1, 1)
                ).duplicate()
        }


        String suffix = channelSuffix(channel)


        // -----------------------------------------
        // SAVE ORIGINAL SPLIT CHANNEL
        // Original bit depth preserved
        // -----------------------------------------

        ImagePlus originalImage = new ImagePlus(
            imageName + suffix + "_original",
            originalPixels.duplicate()
        )

        if (outline != null) {
            originalImage.setRoi(outline)
        }

        originalImage.getCalibration().pixelWidth = PIXEL_WIDTH
        originalImage.getCalibration().pixelHeight = PIXEL_HEIGHT
        originalImage.getCalibration().setUnit(SPATIAL_UNIT)

        File originalFile = new File(
            new File(channelFolder(channel), ORIGINAL_SUBFOLDER),
            imageName + suffix + "_original.tif"
        )

        saveTiff(originalImage, originalFile)

        originalImage.close()


        // -----------------------------------------
        // CREATE 8-BIT GRAYSCALE WORKING COPY
        // -----------------------------------------

        ImageProcessor workingPixels = originalPixels.duplicate()

        // Convert to 8-bit grayscale if not already 8-bit.
        if (!(workingPixels instanceof ByteProcessor)) {
            workingPixels = workingPixels.convertToByte(true)
        }

        ImagePlus readyImage = new ImagePlus(
            imageName + suffix,
            workingPixels
        )

        if (outline != null) {
            readyImage.setRoi(outline)
        }

        readyImage.getCalibration().pixelWidth = PIXEL_WIDTH
        readyImage.getCalibration().pixelHeight = PIXEL_HEIGHT
        readyImage.getCalibration().setUnit(SPATIAL_UNIT)


        // -----------------------------------------
        // SAVE READY FOR ANALYSIS
        // -----------------------------------------

        File readyFolder = new File(
            channelFolder(channel),
            READY_SUBFOLDER
        )

        File readyFile = new File(
            readyFolder,
            imageName + suffix + ".tif"
        )

        if (saveTiff(readyImage, readyFile)) {

            if (outline != null) {

                File roiFile = new File(
                    readyFolder,
                    imageName + suffix + "_annotation.roi"
                )

                new RoiEncoder(
                    roiFile.getAbsolutePath()
                ).write(outline)
            }

            println "   split: " + readyFile.getName() +
                    " (8-bit grayscale)"
        }

        readyImage.close()
    }

    image.close()
}


// ---------------- FIND THE QUPATH OUTLINE ----------------

def findAnnotationOutline(ImagePlus image, String imageName) {

    def overlay = image.getOverlay()

    if (overlay != null) {

        for (int i = 0; i < overlay.size(); i++) {

            Roi shape = overlay.get(i)

            if (OUTLINE_NAME.equals(shape.getName())) {
                return shape
            }
        }
    }

    println "WARNING: " + imageName +
            " has no '" + OUTLINE_NAME +
            "' outline. Step 3 will measure the full image unless you add an ROI."

    return null
}


// ---------------- SHARED HELPERS ----------------

def channelFolder(Map channel) {
    return new File(OUTPUT_FOLDER, channel.name)
}

def channelSuffix(Map channel) {
    return "_" + channel.name.toLowerCase()
}

def listTiffs(File folder) {

    def files = folder.listFiles()

    if (files == null) return []

    return files.findAll {
        it.isFile() &&
        (it.getName().toLowerCase().endsWith(".tif") ||
         it.getName().toLowerCase().endsWith(".tiff"))
    }.sort { it.getName() }
}

def stripTiffExtension(String name) {
    return name.replaceAll(/(?i)\.tiff?$/, "")
}

def saveTiff(ImagePlus image, File file) {

    file.getParentFile().mkdirs()

    IJ.saveAsTiff(image, file.getAbsolutePath())

    if (!file.exists()) {
        println "ERROR: could not save " + file
        return false
    }

    return true
}
