package org.nanopub;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A class to read and write the nanopub profile file, which is a YAML file.
 */
public class NanopubProfile {

    /**
     * The default name of the profile file.
     */
    public final static String IMPLICIT_PROFILE_FILE_NAME = System.getProperty("user.home") + "/.nanopub/profile.yaml";

    private final Map<String, Object> map;

    /**
     * Writes a profile file that names a signer and the key files of that signer. A file that
     * exists is not written over.
     *
     * @param profileFile    the profile file to write
     * @param signer         the IRI of the signer, typically an ORCID IRI; it is written as
     *                       {@code orcid_id}, whatever kind of IRI it is
     * @param privateKeyPath the path of the private key file
     * @param publicKeyPath  the path of the public key file
     * @throws IOException if the file exists already, or cannot be written
     */
    public static void write(File profileFile, String signer, String privateKeyPath, String publicKeyPath) throws IOException {
        if (profileFile.exists()) throw new FileAlreadyExistsException("Profile file already exists: " + profileFile);
        Map<String, Object> content = new LinkedHashMap<>();
        content.put("orcid_id", signer);
        content.put("public_key", publicKeyPath);
        content.put("private_key", privateKeyPath);
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        File parentDir = profileFile.getAbsoluteFile().getParentFile();
        if (parentDir != null) parentDir.mkdirs();
        Files.writeString(profileFile.toPath(), new Yaml(options).dump(content), StandardCharsets.UTF_8);
    }

    /**
     * Constructor that reads the profile file from the default location.
     *
     * @param profileFileName the name of the profile file to read.
     */
    public NanopubProfile(String profileFileName) {
        File profileFile = new File(profileFileName);
        if (profileFile.exists()) {
            Yaml yaml = new Yaml();
            try (InputStream inputStream = new FileInputStream(profileFile)) {
                map = yaml.load(inputStream);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        } else {
            map = new HashMap<>();
        }
    }

    /**
     * Returns the value of the private key in the profile.yaml file.
     *
     * @return the value of private_key in the profile.yaml, iff the file is there and the value is defined.
     * null otherwise.
     */
    public String getPrivateKeyPath() {
        return (String) map.get("private_key");
    }

    /**
     * Returns the value of the orcid_id in the profile.yaml file.
     *
     * @return the value of orcid_id in the profile.yaml, iff the file is there and the value is defined.
     * null otherwise.
     */
    public String getOrcidId() {
        return (String) map.get("orcid_id");
    }

    /**
     * Returns the value of import_space in the profile.yaml file: the space whose short
     * names can be used for templates and queries if nothing else names one.
     *
     * @return the value of import_space in the profile.yaml, iff the file is there and the value is defined.
     */
    public String getImportSpace() {
        Object value = map.get("import_space");
        return value == null ? null : value.toString();
    }

}
