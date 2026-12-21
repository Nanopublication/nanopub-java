package org.nanopub.templates;

import org.nanopub.Nanopub;
import org.nanopub.extra.server.GetNanopub;

import java.io.File;
import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * Retrieves the nanopublications a {@link Template} refers to: the template itself when it is
 * given by its ID, and the nanopublications that hold the possible values of its
 * restricted-choice placeholders.
 * <p>
 * Implementations decide where nanopublications come from (the network, a cache, local
 * files). They are serializable because a {@link Template} is.
 */
@FunctionalInterface
public interface NanopubResolver extends Serializable {

    /**
     * Retrieves nanopublications from the nanopublication network with
     * {@link GetNanopub#get(String)}. The nanopublication is found by the artifact code in
     * what is given, so an IRI within a nanopublication, such as the node of a template
     * (<code>.../RA.../template</code>), retrieves that nanopublication. Null is returned
     * for anything without an artifact code.
     */
    NanopubResolver DEFAULT = NanopubResolver::getFromNetwork;

    /**
     * Retrieves nothing. With this resolver a template is read from its own nanopublication
     * alone, without any network access.
     */
    NanopubResolver NONE = uriOrArtifactCode -> null;

    /**
     * Retrieves a nanopublication.
     *
     * @param uriOrArtifactCode the URI or the artifact code of the nanopublication, or an IRI
     *                          within it
     * @return the nanopublication, or null if it cannot be retrieved
     */
    Nanopub getNanopub(String uriOrArtifactCode);

    /**
     * Returns a resolver that retrieves nanopublications from the given registries only, in
     * place of the default registries of the network. This is how a nanopublication is found
     * that is on a test registry.
     *
     * @param registryUrls the URLs of the registries, asked in this order
     * @return the resolver
     */
    static NanopubResolver forRegistries(List<String> registryUrls) {
        List<String> urls = new ArrayList<>(registryUrls);
        return uriOrArtifactCode -> {
            String artifactCode = LocalNanopubs.getArtifactCode(uriOrArtifactCode);
            return artifactCode == null ? null : GetNanopub.get(artifactCode, urls);
        };
    }

    /**
     * Returns a resolver that finds the given nanopublications without asking for them, and
     * asks the given resolver for all others. This is how a template is used that is not
     * published yet, and how a new version is made of a nanopublication that is signed but
     * not published. A nanopublication is found by its URI, by an IRI within it, such as the
     * node of a template, or by its artifact code.
     *
     * @param nanopubs the nanopublications at hand
     * @param fallback the resolver for all other nanopublications, such as {@link #DEFAULT},
     *                 or {@link #NONE} to retrieve nothing
     * @return the resolver
     */
    static NanopubResolver forNanopubs(Collection<? extends Nanopub> nanopubs, NanopubResolver fallback) {
        Objects.requireNonNull(fallback, "fallback");
        return LocalNanopubs.resolver(nanopubs, fallback);
    }

    /**
     * Returns a resolver that finds the nanopublications of the given files, as
     * {@link #forNanopubs(Collection, NanopubResolver)} finds those it is given, and asks the
     * given resolver for all others.
     *
     * @param files    files with one or more nanopublications each
     * @param fallback the resolver for all other nanopublications, such as {@link #DEFAULT},
     *                 or {@link #NONE} to retrieve nothing
     * @return the resolver
     * @throws IOException if a file cannot be read, or does not hold valid nanopublications
     */
    static NanopubResolver forFiles(Collection<File> files, NanopubResolver fallback) throws IOException {
        Objects.requireNonNull(fallback, "fallback");
        List<String> names = new ArrayList<>();
        for (File file : files) names.add(file.getPath());
        return LocalNanopubs.resolver(names, fallback);
    }

    private static Nanopub getFromNetwork(String uriOrArtifactCode) {
        String artifactCode = LocalNanopubs.getArtifactCode(uriOrArtifactCode);
        return artifactCode == null ? null : GetNanopub.get(artifactCode);
    }

}
