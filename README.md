# LAB

# Part of QuPath/ImageJ/Fiji series 
* Step1_QuPath_export.groovy
* Step2_Split_Channels.groovy
* Step3_Analyze_Corrected_Images.groovy

# Lone Files 
* step 1: Sarah export s100b gfap = Sarah's version of Step1_ because she has ROIs with classes, to be used for images that have classes 
* Export whole images from QuPath vis to tiff = initially to resolve red channel issues, can be used to export the ENTIRE image from QuPath to ImageJ/Fiji
* Part2_split_and_analyze.groovy = old, combined Step2_ and Step3_
* Step3: stain name based analysis: instead of using specified channels, uses stain names at the end of tif files to analyze. Alternative to OG step 3 when your scans are not consistent with channel order.
* Step 2 names not channels: This Fiji script automatically goes through each channel-order folder in Multichannel TIFFs, identifies the stain associated with each channel, and separates the multichannel TIFFs into individual stain-specific images. It preserves the original multichannel images, saves extracted channels in their original bit depth, and creates separate 8-bit grayscale copies in ready_for_analysis for manual correction and downstream analysis.
