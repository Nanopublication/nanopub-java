package org.nanopub.extra.services;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Multimap;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.vocabulary.DCTERMS;
import org.nanopub.Nanopub;
import org.nanopub.NanopubUtils;
import org.nanopub.extra.server.GetNanopub;
import org.nanopub.vocabulary.KPXL;

import java.io.Serializable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Which version a reference to a definition (a view, a template, a preset) currently stands
 * for. A definition floats within a {@code (version-independent IRI, space)} pair via
 * {@code dct:isVersionOf} + {@code gen:governedBy}, or else along an {@code npx:supersedes}
 * chain.
 * <p>
 * The authority checks (signer is a current member+ of the space, the version-independent IRI
 * is a maintained resource of that space, retracted versions skipped) all happen server-side
 * in the {@link #GET_LATEST_GOVERNED_VERSION} query; this class only assembles its inputs and
 * reads its single row.
 * <p>
 * The declaration only takes effect once the version-independent IRI is a maintained
 * resource of the space. Until then the same query resolves the pinned version like an ungoverned
 * one, along its own same-key supersedes chain, so declaring {@code gen:governedBy}
 * before the space maintains that IRI does not freeze the pin.
 * <p>
 * This is the rule that Nanodash applies, and it is kept here so that every tool picks the
 * same version. Nanodash describes it in docs/views-and-presets-as-maintained-resources.md and
 * docs/template-identity-and-governance.md.
 */
public class GovernedVersions {

    private GovernedVersions() {
    } // no instances allowed

    /**
     * The query that gives the head of a nanopublication's same-key supersedes chain.
     */
    public static final String GET_LATEST_VERSION_OF_NP = "RAiRsB2YywxjsBMkVRTREJBooXhf2ZOHoUs5lxciEl37I/get-latest-version-of-np";

    /**
     * The query that gives the current version of a governed pin: the newest version of its
     * {@code (version-independent IRI, space)} pair by a member of the space if the space
     * maintains that IRI, and otherwise the head of the pin's own supersedes chain.
     */
    public static final String GET_LATEST_GOVERNED_VERSION = "RAyB49tPLdgMjwmG9alOjtK2wSvxLGPunfncFk57elB-Q/get-latest-governed-version";

    /**
     * The {@code (version-independent IRI, space)} pair a governed definition version declares, along with
     * the nanopublication declaring it, as plain strings so it can be held by components that
     * are serialized.
     */
    public static class GovernedRef implements Serializable {

        private final String versionIndependentIri;
        private final String space;
        private final String nanopubId;

        private GovernedRef(String versionIndependentIri, String space, String nanopubId) {
            this.versionIndependentIri = versionIndependentIri;
            this.space = space;
            this.nanopubId = nanopubId;
        }

        /**
         * @return the version-independent IRI, i.e. the {@code dct:isVersionOf} target
         */
        public String getVersionIndependentIri() {
            return versionIndependentIri;
        }

        /**
         * @return the governing space, i.e. the {@code gen:governedBy} target
         */
        public String getSpace() {
            return space;
        }

        /**
         * @return the nanopublication declaring the pair, which is the pin the
         * governed-version query resolves from
         */
        public String getNanopubId() {
            return nanopubId;
        }

        /**
         * Whether this declares the same {@code (version-independent IRI, space)} pair as the given one.
         *
         * @param other another pair, may be null
         * @return true if both the version-independent IRI and the space are the same
         */
        public boolean isSamePairAs(GovernedRef other) {
            return other != null && versionIndependentIri.equals(other.versionIndependentIri) && space.equals(other.space);
        }

    }

    /**
     * Finds the space-governed definition embedded in the given nanopublication:
     * an {@code npx:embeds} target that declares both {@code dct:isVersionOf} and
     * {@code gen:governedBy} in the assertion. This is the same shape the
     * {@link #GET_LATEST_GOVERNED_VERSION} query matches on, and it
     * is type-agnostic — it covers governed views, templates, presets and queries
     * alike.
     *
     * @param np the nanopublication to inspect
     * @return the declared version-independent IRI and space, or null if this nanopublication does
     * not embed a governed definition
     */
    public static GovernedRef findGovernedRef(Nanopub np) {
        if (np == null) return null;
        Set<String> embedded = NanopubUtils.getEmbeddedIriIds(np);
        if (embedded.isEmpty()) return null;
        Map<String, String> versionIndependentIris = new HashMap<>();
        Map<String, String> spaces = new HashMap<>();
        for (Statement st : np.getAssertion()) {
            String subj = st.getSubject().stringValue();
            if (!embedded.contains(subj)) continue;
            if (!(st.getObject() instanceof IRI obj)) continue;
            if (st.getPredicate().equals(DCTERMS.IS_VERSION_OF)) {
                versionIndependentIris.put(subj, obj.stringValue());
            } else if (st.getPredicate().equals(KPXL.GOVERNED_BY)) {
                spaces.put(subj, obj.stringValue());
            }
        }
        // Nanopublications embedding more than one governed definition aren't a
        // thing we produce; taking the first match is enough.
        for (Map.Entry<String, String> versionIndependentIri : versionIndependentIris.entrySet()) {
            String space = spaces.get(versionIndependentIri.getKey());
            if (space != null) return new GovernedRef(versionIndependentIri.getValue(), space, np.getUri().stringValue());
        }
        return null;
    }

    /**
     * Builds the query reference resolving the current version of a governed pin: the
     * newest version of its {@code (version-independent IRI, space)} pair if that IRI is a
     * maintained resource of the space, otherwise the head of the pin's own supersedes chain.
     *
     * @param versionIndependentIri the version-independent IRI (the {@code dct:isVersionOf} target)
     * @param spaceIri              the governing space
     * @param pinId                 the nanopublication of the pinned version
     * @return the query reference
     */
    public static QueryRef getQueryRef(String versionIndependentIri, String spaceIri, String pinId) {
        Multimap<String, String> params = ArrayListMultimap.create();
        params.put("kind", versionIndependentIri);
        params.put("space", spaceIri);
        params.put("pin", pinId);
        return new QueryRef(GET_LATEST_GOVERNED_VERSION, params);
    }

    /**
     * Builds the query reference resolving the current version for the given pair,
     * pinned at the nanopublication it was read off.
     *
     * @param ref the version-independent IRI and space
     * @return the query reference
     */
    public static QueryRef getQueryRef(GovernedRef ref) {
        return getQueryRef(ref.getVersionIndependentIri(), ref.getSpace(), ref.getNanopubId());
    }

    /**
     * Reads the definition IRI off a {@link #GET_LATEST_GOVERNED_VERSION} response.
     *
     * @param response the query response, may be null
     * @return the {@code version} value of the single row, or null if the response
     * is null or empty
     */
    public static String getVersionIri(ApiResponse response) {
        return getValue(response, "version");
    }

    /**
     * Reads the IRI of the nanopublication containing the current governed version
     * off a {@link #GET_LATEST_GOVERNED_VERSION} response.
     *
     * @param response the query response, may be null
     * @return the {@code np} value of the single row, or null if the response is
     * null or empty
     */
    public static String getVersionNanopubIri(ApiResponse response) {
        return getValue(response, "np");
    }

    private static String getValue(ApiResponse response, String key) {
        if (response == null || response.getData().isEmpty()) return null;
        String value = response.getData().get(0).get(key);
        if (value == null || value.isEmpty()) return null;
        return value;
    }

    /**
     * The {@code mode} the {@link #GET_LATEST_GOVERNED_VERSION} query reports
     * when the space doesn't maintain the version-independent IRI and it followed the pin's supersedes chain
     * instead.
     */
    static final String MODE_SUPERSEDES = "supersedes";

    /**
     * How many hand-overs a single resolution follows at most. Real chains have one or two;
     * the bound only keeps a malformed one from looping.
     */
    static final int MAX_HANDOVERS = 8;

    /**
     * Where a definition reference lands: the nanopublication holding the version it stands
     * for, and that version's own IRI where the governed-version query named it. The IRI is
     * null where only a supersedes lookup was involved; the caller then takes the definition
     * the nanopublication embeds, as for any supersedes head.
     *
     * @param nanopubId  the nanopublication of the version
     * @param versionIri the version's IRI, or null if not known from the query
     */
    public record Resolution(String nanopubId, String versionIri) {

        /**
         * Whether this resolution stays at the given nanopublication.
         *
         * @param npId the nanopublication of the pinned version
         * @return true if there is nothing newer to move to
         */
        public boolean staysAt(String npId) {
            return nanopubId == null || nanopubId.equals(npId);
        }

    }

    /**
     * Builds the query reference for the head of a nanopublication's same-key supersedes
     * chain.
     *
     * @param npId the nanopublication
     * @return the query reference
     */
    public static QueryRef getSupersedesQueryRef(String npId) {
        return new QueryRef(GET_LATEST_VERSION_OF_NP, "np", npId);
    }

    /**
     * Reads the head of a supersedes chain off a {@link #GET_LATEST_VERSION_OF_NP}
     * response. Only a single row names a head: a chain that forked has several, and none of
     * them is then taken.
     *
     * @param response the query response, may be null
     * @return the {@code latest} value of the single row, or null if the response is null or
     * doesn't have exactly one row
     */
    public static String getSupersedesHead(ApiResponse response) {
        if (response == null || response.getData().size() != 1) return null;
        return getValue(response, "latest");
    }

    /**
     * The two lookups a resolution is made of: the response to a query, and a
     * nanopublication. They are kept apart from the rule so that it doesn't depend on how
     * they are answered (from a cache, or directly).
     * <p>
     * A lookup that fails says so by throwing, and the exception passes through
     * {@link #resolve(Nanopub, Lookups)} to the caller. Returning nothing means something
     * else: that there is no candidate, respectively no such nanopublication, in which case
     * resolution stays where it is.
     */
    public interface Lookups {

        /**
         * @param ref the governed-version query for a pin (see {@link #getQueryRef(GovernedRef)})
         *            or the supersedes query for a nanopublication (see
         *            {@link #getSupersedesQueryRef(String)})
         * @return its response, or null if there is none
         */
        ApiResponse query(QueryRef ref);

        /**
         * @param npId a nanopublication reached along a supersedes chain
         * @return the nanopublication, or null if there is none to be had
         */
        Nanopub nanopub(String npId);

    }

    /**
     * Resolves a reference to a definition (a view, a template, a preset) to the version it
     * currently stands for, also where the definition was handed over from one authority to
     * another along the way.
     * <p>
     * A pin that declares {@code gen:governedBy} resolves through the governed-version query;
     * one that doesn't follows its own supersedes chain. Whenever that lands on a version by
     * way of a supersedes chain — an ungoverned pin's head, or the head the query falls back to
     * while the space doesn't maintain the version-independent IRI — and that version declares a governance pair
     * other than the one just resolved, the key that published it has handed the definition
     * over: from no governance to a space, or from a space that let go of it (no longer
     * maintains that IRI) to another one. Resolution then carries on from that version within
     * its own pair, which takes effect only once the receiving space maintains that IRI (the
     * query checks this, and otherwise just returns that version). A space that maintains the
     * version-independent IRI keeps it: a governed result is final, whatever later versions by its members
     * declare, so a member cannot move a definition out of its space.
     *
     * @param pinned  the nanopublication of the referenced version
     * @param lookups how the queries and nanopublications along the way are looked up
     * @return where the reference lands, which is the pin itself if nothing newer applies
     */
    public static Resolution resolve(Nanopub pinned, Lookups lookups) {
        String pinId = pinned.getUri().stringValue();
        Resolution current = new Resolution(pinId, null);
        GovernedRef ref = findGovernedRef(pinned);
        Set<String> seen = new HashSet<>();
        seen.add(pinId);
        if (ref == null) {
            String headId = getSupersedesHead(lookups.query(getSupersedesQueryRef(pinId)));
            if (headId == null || headId.equals(pinId)) return current;
            current = new Resolution(headId, null);
        } else {
            ApiResponse response = lookups.query(getQueryRef(ref));
            String npId = getVersionNanopubIri(response);
            // No candidate: the pin is the floor.
            if (npId == null) return current;
            current = new Resolution(npId, getVersionIri(response));
            if (!MODE_SUPERSEDES.equals(getValue(response, "mode"))) return current;
        }
        // The current version was reached along a supersedes chain. If it declares a pair of
        // its own, the definition was handed over, and resolution carries on within that pair.
        for (int i = 0; i < MAX_HANDOVERS; i++) {
            if (!seen.add(current.nanopubId())) break;
            GovernedRef next = findGovernedRef(lookups.nanopub(current.nanopubId()));
            if (next == null || next.isSamePairAs(ref)) break;
            ApiResponse response = lookups.query(getQueryRef(next));
            String npId = getVersionNanopubIri(response);
            // The receiving space maintains the version-independent IRI but has no version of it: the version
            // handing it over is the floor.
            if (npId == null) break;
            current = new Resolution(npId, getVersionIri(response));
            if (!MODE_SUPERSEDES.equals(getValue(response, "mode"))) break;
            ref = next;
        }
        return current;
    }

    // What follows is not part of the rule: the lookups as the network answers them, without
    // a cache.

    /**
     * Resolves a reference to a definition to the version it currently stands for, see
     * {@link #resolve(Nanopub, Lookups)}, with the lookups answered by the network
     * ({@link #NETWORK}), without a cache.
     *
     * @param pinned the nanopublication of the referenced version
     * @return where the reference lands, which is the pin itself if nothing newer applies
     * @throws LookupFailedException if a query is not answered or a nanopublication along the
     *                               way cannot be retrieved; the version the reference stands
     *                               for is then not known
     */
    public static Resolution resolve(Nanopub pinned) {
        return resolve(pinned, NETWORK);
    }

    /**
     * Says that a lookup of a resolution has failed: a query that got no answer, or a
     * nanopublication that could not be retrieved. This is not the same as an answer without
     * a candidate. After a failure it is not known which version a reference stands for, and
     * taking the pinned version for it would silently give an older one.
     */
    public static class LookupFailedException extends RuntimeException {

        /**
         * @param message what could not be looked up, and why
         */
        public LookupFailedException(String message) {
            super(message);
        }

        /**
         * @param message what could not be looked up, and why
         * @param cause   the failure of the lookup
         */
        public LookupFailedException(String message, Throwable cause) {
            super(message, cause);
        }

    }

    /**
     * Lookups answered by the network, without a cache: a query by the query services
     * ({@link QueryAccess#get(QueryRef)}), and a nanopublication by the registries
     * ({@link GetNanopub#get(String)}). They never hide a failure: a query that is not
     * answered and a nanopublication that cannot be retrieved make them throw a
     * {@link LookupFailedException}.
     */
    public static final Lookups NETWORK = lookups(GetNanopub::get);

    /**
     * Returns lookups that ask the query services for a query, without a cache, and the given
     * function for a nanopublication. As for {@link #NETWORK}, they never hide a failure: a
     * query that is not answered makes them throw a {@link LookupFailedException}, and so
     * does a nanopublication for which the function gives null or throws.
     *
     * @param nanopubs gives the nanopublication for a URI, for instance from files or from
     *                 registries other than the default ones
     * @return the lookups
     */
    public static Lookups lookups(Function<String, Nanopub> nanopubs) {
        Objects.requireNonNull(nanopubs, "nanopubs");
        return new Lookups() {

            @Override
            public ApiResponse query(QueryRef ref) {
                ApiResponse response;
                try {
                    response = QueryAccess.get(ref);
                } catch (FailedApiCallException | APINotReachableException | NotEnoughAPIInstancesException | RuntimeException ex) {
                    throw new LookupFailedException("The query " + ref.getQueryId() + " was not answered: " + describe(ex), ex);
                }
                if (response == null) throw new LookupFailedException("The query " + ref.getQueryId() + " was not answered");
                return response;
            }

            @Override
            public Nanopub nanopub(String npId) {
                Nanopub np;
                try {
                    np = nanopubs.apply(npId);
                } catch (RuntimeException ex) {
                    throw new LookupFailedException("The nanopublication <" + npId + "> could not be retrieved: " + describe(ex), ex);
                }
                if (np == null) throw new LookupFailedException("The nanopublication <" + npId + "> could not be retrieved");
                return np;
            }

        };
    }

    private static String describe(Exception ex) {
        return ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
    }

}
