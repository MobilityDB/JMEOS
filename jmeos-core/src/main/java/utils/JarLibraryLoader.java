/*****************************************************************************
 *
 * This MobilityDB code is provided under The PostgreSQL License.
 * Copyright (c) 2020-2026, Université libre de Bruxelles and MobilityDB
 * contributors
 *
 * Permission to use, copy, modify, and distribute this software and its
 * documentation for any purpose, without fee, and without a written
 * agreement is hereby granted, provided that the above copyright notice and
 * this paragraph and the following two paragraphs appear in all copies.
 *
 * IN NO EVENT SHALL UNIVERSITE LIBRE DE BRUXELLES BE LIABLE TO ANY PARTY FOR
 * DIRECT, INDIRECT, SPECIAL, INCIDENTAL, OR CONSEQUENTIAL DAMAGES, INCLUDING
 * LOST PROFITS, ARISING OUT OF THE USE OF THIS SOFTWARE AND ITS DOCUMENTATION,
 * EVEN IF UNIVERSITE LIBRE DE BRUXELLES HAS BEEN ADVISED OF THE POSSIBILITY
 * OF SUCH DAMAGE.
 *
 * UNIVERSITE LIBRE DE BRUXELLES SPECIFICALLY DISCLAIMS ANY WARRANTIES,
 * INCLUDING, BUT NOT LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY
 * AND FITNESS FOR A PARTICULAR PURPOSE. THE SOFTWARE PROVIDED HEREUNDER IS ON
 * AN "AS IS" BASIS, AND UNIVERSITE LIBRE DE BRUXELLES HAS NO OBLIGATIONS TO
 * PROVIDE MAINTENANCE, SUPPORT, UPDATES, ENHANCEMENTS, OR MODIFICATIONS.
 *
 *****************************************************************************/

package utils;

import jnr.ffi.LibraryLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.net.URL;

/**
 * Utility library to permit the loading of a library in a JAR.
 * <a href="https://github.com/jnr/jnr-ffi/issues/93#issuecomment-717760847">...</a>
 *
 * @param <T> Library defined interface
 * @author Killian Monier and Nidhal Mareghni
 * @since 13/08/2023
 */
public class JarLibraryLoader<T> {

	private static final Logger logger = LoggerFactory.getLogger(JarLibraryLoader.class);

	private final Class<T> libraryClass;
	private final String libraryName;
	private final String projectPath = System.getProperty("user.dir");

	/**
	 * Constructor of this class.
	 *
	 * @param libraryClass Class of the library defined interface
	 * @param libraryName  Name of the library
	 */
	public JarLibraryLoader(Class<T> libraryClass, String libraryName) {
		this.libraryClass = libraryClass;
		this.libraryName = libraryName;
	}

	/**
	 * Create a new instance of {@link JarLibraryLoader}
	 *
	 * @param libraryClass Class of the library defined interface
	 * @param libraryName  Name of the library
	 * @param <T>          Library defined interface
	 * @return New instance of JarLibraryLoader
	 */
	public static <T> JarLibraryLoader<T> create(Class<T> libraryClass, String libraryName) {
		return new JarLibraryLoader<>(libraryClass, libraryName);
	}

	public void print_parent_dir() {
		System.out.println(projectPath);
	}

	/**
	 * Copies a file from the JAR resources to a specified destination on the local file system.
	 *
	 * @param resourcePath    The path of the file within the JAR resources to copy.
	 * @param destinationPath The path of the destination where the file will be copied to.
	 * @throws IOException           If an I/O error occurs during the copying process.
	 * @throws FileNotFoundException If the specified resource path cannot be found in the JAR resources.
	 */
	public static void copyFileFromJar(String resourcePath, String destinationPath) throws IOException {
		File destinationFile = new File(destinationPath);
		File parentDirectory = destinationFile.getParentFile();
		if (!parentDirectory.exists()) {
			parentDirectory.mkdirs();
		}

		URL resourceUrl = JarLibraryLoader.class.getResource(resourcePath);
		if (resourceUrl == null) {
			throw new FileNotFoundException("Resource not found: " + resourcePath);
		}

		try (InputStream inputStream = resourceUrl.openStream();
			 OutputStream outputStream = new FileOutputStream(destinationPath)) {

			byte[] buffer = new byte[1024];
			int length;
			while ((length = inputStream.read(buffer)) > 0) {
				outputStream.write(buffer, 0, length);
			}
		}
	}

	/**
	 * Retrieves the name of the operating system on which the Java program is running.
	 *
	 * @return The name of the operating system (e.g., "Windows", "Linux", "macOS").
	 */
	public static String getOSName() {
		String osName = System.getProperty("os.name").toLowerCase();

		if (osName.contains("win")) {
			return "Windows";
		} else if (osName.contains("mac")) {
			return "macOS";
		} else if (osName.contains("nix") || osName.contains("nux") || osName.contains("aix")) {
			return "Linux";
		} else if (osName.contains("sunos")) {
			return "Solaris";
		} else {
			return "Unknown";
		}
	}

	/**
	 * Provide the library instance.
	 *
	 * @return The library instance
	 */
	public T getLibraryInstance(){
		String libraryPath;
		String libName;
		if (System.getenv("GITHUB_WORKFLOW") != null) {
			logger.debug("Running on GitHub Workflow");
			// Use the LD_LIBRARY_PATH to locate the library
			String ldLibraryPath = System.getenv("LD_LIBRARY_PATH");
			if (ldLibraryPath != null && !ldLibraryPath.isEmpty()) {
				libraryPath = ldLibraryPath;
				logger.debug("GitHub workflow remote environment path: " + libraryPath);
			} else {
				throw new RuntimeException("LD_LIBRARY_PATH is not set in GitHub Actions environment");
			}
			libName= "meos";
		}
		else {
		if (getOSName().equals("Linux")) {
			logger.debug("Running on Linux");
			libraryPath = projectPath + "/src";
			logger.debug("Linux library path: " + libraryPath);
//			copyFileFromJar("/jmeos/lib", projectPath + "/src/lib");
//          System.out.println("File copied successfully to: " + projectPath + "/src/lib");
//          return LibraryLoader.create(libraryClass).search(projectPath + "/src/lib").load(libraryName);
			libName= "libmeos.so";
        } else if (getOSName().equals("Running on Windows")) {
			logger.debug("In Windows");
			libraryPath = projectPath + "\\src\\lib";
			logger.debug("Looking for library at: " + projectPath + libraryPath);
//			return LibraryLoader.create(libraryClass).search(projectPath + "\\src\\lib").load(libraryName);
			libName= "libmeos.so";
		} else {
			throw new UnsupportedOperationException("JMEOS is only supported on Linux and Windows OS");
		}
		}

		try {
			logger.debug("Loading library from: " + libraryPath);
			return LibraryLoader.create(libraryClass).search(libraryPath).load(libName);
		}
		catch (Exception e) {
			System.err.println("Unexpected error: " + e.getMessage());
			throw new RuntimeException(e);
		}
	}
}