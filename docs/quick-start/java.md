## Create a Nanopublication

!!! info "Prerequisite for creating/publishing"

	To create and publish nanopublications, you need to first make sure you have a local keypair. To create such a keypair, run just once:
    ``` Java
    MakeKeys.make("~/.nanopub/id", SignatureAlgorithm.RSA);
    ```

``` Java
NanopubCreator npCreator = new NanopubCreator(true);
final ValueFactory vf = SimpleValueFactory.getInstance();
final IRI anne = vf.createIRI("https://example.com/anne");
npCreator.addAssertionStatement(anne, RDF.TYPE, vf.createIRI("https://schema.org/Person"));
npCreator.addProvenanceStatement(PROV.WAS_ATTRIBUTED_TO, anne);
npCreator.addPubinfoStatement(RDF.TYPE, vf.createIRI("http://purl.org/nanopub/x/ExampleNanopub"));
Nanopub np = npCreator.finalizeNanopub(true);
```

## Sign a Nanopublication

!!! info "Prerequisite for signing/publishing"

    Before you can sign and publish you should [setup your profile](/nanopub/getting-started/setup), check if it is properly set by running `np profile` in your terminal.

```java
Nanopub signedNp = SignNanopub.signAndTransform(np, TransformContext.makeDefault());
```

`TransformContext.makeDefault()` reads the profile file `~/.nanopub/profile.yaml`: the signer is its
`orcid_id`, and the key is the one it names as `private_key`, or `~/.nanopub/id_rsa` if it names
none. `makeDefault(profileFile)` reads another profile file. To make the key files and a profile
that names them and their signer in one step, as `np mkkeys -s` does:

```java
MakeKeys.make("~/.nanopub/id", SignatureAlgorithm.RSA, "https://orcid.org/0000-0000-0000-0000",
        new File(NanopubProfile.IMPLICIT_PROFILE_FILE_NAME));
```

Nothing is made if the profile file exists already. A signature made with a key that the network
does not know for the signer is valid, but cannot be attributed. To find out before signing, as
`np sign` does:

```java
TransformContext context = TransformContext.makeDefault();
ProfileKeyCheck.Result check = ProfileKeyCheck.check(context.getSigner(),
        SignatureUtils.encodePublicKey(context.getKey().getPublic()));
if (!check.isAcceptable()) System.err.println(check.message());
```

The URI of the signed nanopublication is `signedNp.getUri()`.

## Publish a Nanopublication

!!! info "Prerequisite for creating/publishing"

	To create and publish nanopublications, you need to first make sure you have a local keypair. To create such a keypair, run just once:
    ```java
    MakeKeys.make("~/.nanopub/id", SignatureAlgorithm.RSA);
    ```

### Publish to the Test Server

```java
PublishNanopub.publishToTestServer(signedNp);
```

### Publish to the Production Server

```java
String url = PublishNanopub.publish(signedNp);   // where the nanopublication can be retrieved
```

### Retrieve a Nanopublication

```java
Nanopub np = GetNanopub.get("https://w3id.org/np/RA...");
// From the test registry, or from other registries of your choice, as `np get --test` and `-u`:
Nanopub testNp = GetNanopub.get("https://w3id.org/np/RA...", List.of(PublishNanopub.TEST_SERVER_URL));
```

## Verification of unpublished Nanopublications

Besides strict syntactical requirements a nanopub has to fulfill to be published 
there are a bunch of best practices, which should be honored. With the command line
tool you can use 

```bash
np check myNanopub.trig -v 
```

to see a list of issues. To ensure you only publish nanopubs that meet all best practices 
use the flag `--strict` when publishing:

```bash
np publish --strict myNanopub.trig -v 
```

In the java API you can use 

```java
NanopubVerifier verifier = new NanopubVerifier(nanopub);
verifier.verify();
verifier.getIssues();
```

To also look for mistakes that only show against other nanopublications, such as a new version
that gives the resource it introduces a new IRI, use `np check --network`, or in Java:

```java
List<NetworkFinding> findings = new NetworkChecker().check(nanopub);
```

### Best Practices

The best practices that are verified are the following:

- The creation timestamp of the nanopub is not in the future and not older than one hour.
- The nanopub has a label.
- The nanopub has a type.
- The nanopub uses an assertion template and a provenance template.
- The nanopub has a signer and the signer is also a creator of the nanopub.
- The nanopub contains the graph uris: ...Head, ...assertion, ...provenance, and ...pubinfo.
- The nanopub consists of below than 1200 triples and is smaller than 10MB.

## Reading a Template

A template is a nanopublication that describes how nanopublications of a certain kind are
structured: the statements they consist of, the placeholders to be filled in, and the
constraints on the values. `Template` reads one:

```java
// Fetches the template nanopublication from the network:
Template template = new Template("https://w3id.org/np/RAEzjboN_ipuwsFnvhqAl9Fy7fZl34cGZ1QhJ-7cbbGGM");
// Or from a nanopublication at hand, such as a file that is not published yet:
Template template = new Template(new NanopubImpl(new File("my-template.trig")));

for (IRI statement : template.getStatementIris()) {
    IRI subject = template.getSubject(statement);
    IRI predicate = template.getPredicate(statement);
    Value object = template.getObject(statement);
    boolean optional = template.isOptionalStatement(statement);
    if (object instanceof IRI placeholder && template.isPlaceholder(placeholder)) {
        String label = template.getLabel(placeholder);
        String regex = template.getRegex(placeholder);       // null if unconstrained
        boolean isLiteral = template.isLiteralPlaceholder(placeholder);
    }
}
```

A grouped statement is one entry of `getStatementIris()`, and `getStatementIris(group)`
lists its members. `getStatementErrors()` reports statements that cannot produce valid
nanopublications.

Reading a template needs no network access. Only the possible values of a restricted-choice
placeholder that are kept in another nanopublication (`nt:possibleValuesFrom`) are fetched,
when `getPossibleValues(placeholder)` is first called. Pass a `NanopubResolver` to decide
where nanopublications come from, or `NanopubResolver.NONE` to never fetch any:

```java
Template template = new Template(nanopub, NanopubResolver.NONE);
```

`getDescription()` and `getStatementDescription(statement)` return the text as published.
It may contain HTML and is not sanitized.

## Checking a Nanopublication against its Templates

A nanopublication names the templates it was made from in its publication info.
`TemplateComplianceChecker` retrieves them and checks whether the nanopublication is what filling
them in would give:

```java
TemplateComplianceChecker checker = new TemplateComplianceChecker();
ComplianceReport report = checker.check(nanopub);
if (!report.isCompliant()) {
    for (ComplianceIssue issue : report.getErrors()) {
        System.out.println(issue.graph() + ": " + issue.message());
    }
}
```

An error is, for instance, a statement of a template that is not optional and has no triples, a
triple of the assertion that belongs to no statement, or a value that breaks a constraint of its
placeholder. `report.getWarnings()` has what does not keep the nanopublication from complying,
such as a triple of the publication info that no template has a statement for. A checker keeps
the templates it has retrieved, so use one for many nanopublications.

The classes underneath can be used on their own. `TemplateMatcher` assigns the triples of one
graph to the statements of one template, `PlaceholderMatcher` checks a single value against a
placeholder, and `BindingContext` holds the values bound:

```java
BindingContext context = BindingContext.forNanopub(template, nanopub);
TemplateMatch match = new TemplateMatcher(template).match(nanopub.getAssertion(), context);
match.getMissingStatements();   // statements that are not optional and have no triples
match.getUnusedTriples();       // triples that belong to no statement
match.getViolations();          // values that break a constraint
Value name = context.get(placeholderIri);
```

## Filling a Template

`TemplateFiller` makes a nanopublication from templates and the values of their placeholders, as
the publishing form of Nanodash does. A `FillRequest` names the templates and gives the values,
each under the name of its placeholder:

```java
FillRequest request = new FillRequest("https://w3id.org/np/RAEFAt-QcFK0ZhqfvlsmS10BnzGJA0xwOICZXkO-ai87k")
        .set("query", "get-things")
        .set("title", "Get things")
        .set("description", "Returns three things.")
        .set("endpoint", "https://w3id.org/np/l/nanopub-query-1.1/repo/full")
        .set("license", "http://www.apache.org/licenses/LICENSE-2.0")
        .set("sparql", "select * where { ?s ?p ?o } limit 3")
        .setCreator(creatorIri);
try {
    Nanopub nanopub = new TemplateFiller().fill(request);   // not signed
} catch (TemplateFillException ex) {
    ex.getProblems().forEach(System.out::println);
}
```

The nanopublication gets the template links, the introduced and embedded resources, the types and
the label that the form would give it. Its provenance and publication info are made from the
templates the request names, and otherwise from the default provenance template of the assertion
template, or "Attributed to myself/others", and from the templates for the creator and the license.

A value is written as it would be typed into the form: an IRI in full, a name that is minted
within the nanopublication, or the text of a literal. A statement that is repeated takes the
values `name`, `name__1`, `name__2` and so on; `request.getValues().add("name", "...")` gives the
next one. Nothing is made if something is wrong: `TemplateFillException` lists all values that are
missing or break a constraint, all names no placeholder answers to, and all values that would be
lost because the statement they belong to is left out.

A request has the parameters of a link to the publishing form of Nanodash, and is read from and
written as one with `FillRequest.fromUrl`, `fromJson`, `toQueryString` and `toJson`.

The label of a value that is an IRI is given with `request.getValues().setLabel("name", "...")`,
which is `param_<name>__label` in a link. A value that is an AIDA sentence is given by the IRI of
the sentence, which `AidaSentence.toIri` builds and `AidaSentence.toSentence` reads back:

```java
request.set("claim", AidaSentence.toIri("Malaria is transmitted by mosquitoes.").stringValue());
```

### Which version of a template is used

A template that is named by the IRI of its template node or by the URI of its nanopublication is
used at exactly that version. One that is named by its version-independent IRI (the
`dct:isVersionOf` target of the template node) is used at its latest version, and
`request.setLatestTemplateVersion(true)` asks for the latest version of the assertion template
also where the request names a version. Nothing is made if the latest version cannot be looked
up. `filler.getTemplate(iri, false)` gives the template at the version that a request for that IRI
is filled with.

### Short names of templates

A space can give a short name to a template, such as `evidence-item`. A request that names the
space can use such a name in place of the IRI, for the assertion, the provenance and the
publication info templates:

```java
FillRequest request = new FillRequest("evidence-item")
        .setImportSpace("example")            // https://w3id.org/spaces/example, or an IRI in full
        .set("claim", "http://example.com/claim")
        .setCreator(creatorIri);
Nanopub nanopub = new TemplateFiller().fill(request);
request.getTemplate();                        // the IRI that the name stood for
```

The filler replaces the names in the request by the IRIs they stand for, and the nanopublication
names its templates by these IRIs. A name without a space, and a name that the space gives to no
template or to more than one, is a problem of the request. `TemplateNames.list(spaceIri, null,
GovernedVersions.NETWORK)` lists the names of a space, and `new
NanopubProfile(NanopubProfile.IMPLICIT_PROFILE_FILE_NAME).getImportSpace()` is the default space of
the profile, which the command line uses and a filler does not.

### The parameters of a template

`TemplateParams.of(template)` lists what a request can give for a template, as `np fill
--params-of` prints it: for each placeholder that takes a value, the name of its parameter, its
label, the kind of value, the values to choose from, its default, and whether it is required or
can be repeated.

```java
for (TemplateParams.Param param : TemplateParams.of(new Template(templateIri))) {
    System.out.println(param.name() + (param.required() ? " (required): " : " (optional): ") + param.kind());
}
```

### Where the nanopublications come from

A filler retrieves templates, and the nanopublication that a new one is a version of, with a
`NanopubResolver`: from the nanopublication network if none is given. To use a template that is
not published yet, or to make a new version of a nanopublication that is signed but not
published, give the filler the nanopublications at hand, or the files that hold them (`-t` on the
command line):

```java
NanopubResolver resolver = NanopubResolver.forNanopubs(List.of(myTemplate, signedNp), NanopubResolver.DEFAULT);
// or: NanopubResolver.forFiles(List.of(new File("my-template.trig")), NanopubResolver.DEFAULT);
FillRequest request = new FillRequest(myTemplate.getUri().stringValue())
        .setSource(FillRequest.Mode.SUPERSEDE, signedNp.getUri().stringValue());
Nanopub newVersion = new TemplateFiller(resolver).fill(request);
```

A nanopublication at hand is found by its URI, by an IRI within it, such as the node of a
template, or by its artifact code. All others are asked from the second resolver;
`NanopubResolver.NONE` retrieves nothing. `NanopubResolver.forRegistries(urls)` retrieves from the
given registries in place of the default ones (`-u`). To ask the test registry too, so that a
nanopublication that is only there gets a new version (`np fill --test`):

```java
List<String> registries = new ArrayList<>(NanopubServerUtils.getRegistryServerList());
registries.add(PublishNanopub.TEST_SERVER_URL);
TemplateFiller filler = new TemplateFiller(NanopubResolver.forRegistries(registries));
```

A form can check each value while it is typed, by the rules the filler applies, and start a field
with the default value of its placeholder:

```java
PlaceholderMatcher matcher = PlaceholderMatcher.of(template, placeholderIri);
BindingContext context = BindingContext.forNewNanopub(template, "http://purl.org/nanopub/temp/np001/", creatorIri);
MatchResult result = matcher.match(new RawValue("10.1234/abc"), context);
result.violations();            // what is wrong with the value as typed, each with its kind
Value start = matcher.getDefault(context);     // null if the placeholder has no default
RawValue shown = matcher.toRaw(start, context);  // the default as it would be typed
```

A text that cannot be a value at all, such as a name with a colon in it, gives a violation whose
value is null.

To make a new version of a nanopublication, read its request back, change it, and say what the
new nanopublication is to the old one:

```java
ComplianceReport report = new TemplateComplianceChecker().check(published);
FillRequest request = FillRequest.of(report)
        .set("title", "Get three things")
        .setSource(FillRequest.Mode.SUPERSEDE, published.getUri().stringValue());
Nanopub newVersion = new TemplateFiller().fill(request);
```

With `SUPERSEDE` and `OVERRIDE` the resources the old nanopublication introduces keep their IRIs
and the root definition stays; with `DERIVE` everything is minted anew. The request that is read
back does not have the link the nanopublication itself has to an earlier version. Read it only
from a nanopublication that complies with its templates (`report.isCompliant()`), as content the
templates do not account for is not in it.

To read an existing nanopublication for other templates than the ones it names, as the form does
when it is opened with `use`, `supersede` or `derive`, use a `SourceReader`. It takes the creator
of the nanopublication to make, if there is one, which `nt:CREATOR` then stands for:

```java
SourceReader reader = new SourceReader(published, creatorIri);
TemplateMatch assertion = reader.readAssertion(newerAssertionTemplate);
TemplateValues values = reader.getValues(assertion);   // by the names of the placeholders
assertion.getUnusedTriples();                          // what the template has no statement for
Map<Template, TemplateMatch> pubinfo = reader.readPubinfo(pubinfoTemplates);
reader.getUnreadPubinfo();                             // what no publication info template took
```

Each publication info template is matched against all of the publication info, except what a
template marked as transient has taken: what it says is about that nanopublication alone, and it
gives no values. A template that takes any triple, such as the one for statements written by hand,
gets only what no other template took, and nothing of what a fill writes by itself, such as the
creation time. `readPubinfo` with a list of templates reads them in that order. `FillRequest.of`
reads a nanopublication this way, for the templates it names.

## Running a Query

A query that is published as a nanopublication is run by its ID, which is the artifact code of
the nanopublication and the name of the query. A `QueryRequest` names the query and gives the
values of its parameters:

```java
// The latest nanopublications of a user:
ApiResponse answer = new QueryRequest("RA3MHN9nl1Erz9W-1HpyNp2CSJBQ2uS5vlSDLARla45w4/get-latest-nanopubs-by-user")
        .add("user", "https://orcid.org/0000-0002-1825-0097")
        .run();
for (ApiResponseEntry row : answer.getData()) {
    System.out.println(row.get("np") + " " + row.get("label") + " " + row.get("date"));
}
```

`add` gives a parameter one more value, for a parameter that can be given several times, and
`set` gives its only value. Before any query service is asked, the parameters are held against
those that the query has: a required parameter without a value gives a
`MissingParameterException`, which names the missing parameters (`getMissingParams()`) and
describes all parameters of the query (`getParamsDescription()`). A query that cannot be
retrieved is run with the parameters as given.

A space can give a short name to a query, such as `find-things`. A request that names the space
can use the name in place of the ID. If the query requires a parameter `space` for an IRI, it gets
that space, unless a value is given:

```java
ApiResponse answer = new QueryRequest("find-things").setImportSpace("example").run();
```

A name without a space, and a name that the space gives to no query or to more than one, gives a
`ShortNames.NotResolvedException`. `QueryNames.list(spaceIri, null, GovernedVersions.NETWORK::query)`
lists the names of a space.

`request.prepare()` gives the `QueryRef` as it is run, with the ID that a name stood for and the
completed parameters, without running it. Pass it to `QueryAccess.get`, or to a `QueryAccess` of
your own to take the rows as they arrive, or the RDF of a CONSTRUCT query:

```java
QueryRef ref = new QueryRequest("find-things").setImportSpace("example").prepare();
new QueryAccess() {
    protected void processHeader(String[] line) { ... }
    protected void processLine(String[] line) { ... }
    protected void processRdfContent(Model model) { ... }
}.call(ref);
```

The query services are those of the nanopublication network. The system property
`nanopub.query.instances` (or the environment variable `NANOPUB_QUERY_INSTANCES`) names others,
for the whole program: `QueryCall.TEST_INSTANCE_URL` is the query service of the test network,
which `np query --test` asks.
