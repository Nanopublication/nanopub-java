package org.nanopub.templates;

import java.io.Serializable;

/**
 * A value as a person or a program gives it for a placeholder, before it is turned into the
 * RDF value that goes into the nanopublication. What the text means depends on the kind of
 * placeholder, see {@link PlaceholderMatcher#toValue(RawValue, BindingContext)}.
 *
 * @param text        the text of the value; never null, empty for no value
 * @param languageTag the language tag chosen for a literal whose placeholder leaves the
 *                    language open, or null
 * @param datatype    the datatype chosen, as a full IRI or with the prefix {@code xsd:}, for a
 *                    literal whose placeholder lists several, or null
 */
public record RawValue(String text, String languageTag, String datatype) implements Serializable {

    /**
     * Creates a raw value. A null text stands for no value, a blank language tag or datatype
     * for none.
     *
     * @param text        the text of the value
     * @param languageTag the language tag, or null
     * @param datatype    the datatype, or null
     */
    public RawValue {
        if (text == null) text = "";
        if (languageTag != null && languageTag.isBlank()) languageTag = null;
        if (datatype != null && datatype.isBlank()) datatype = null;
    }

    /**
     * Creates a raw value without a datatype.
     *
     * @param text        the text of the value
     * @param languageTag the language tag, or null
     */
    public RawValue(String text, String languageTag) {
        this(text, languageTag, null);
    }

    /**
     * Creates a raw value without a language tag.
     *
     * @param text the text of the value
     */
    public RawValue(String text) {
        this(text, null, null);
    }

    /**
     * @return true if this stands for no value
     */
    public boolean isEmpty() {
        return text.isEmpty();
    }

}
