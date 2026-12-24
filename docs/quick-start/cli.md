# UNIX Command-Line (CLI)

Java Command Line Interface
===========================

This is the documentation of the java cli of nanopub.java.

## A First Nanopublication

This is one path from nothing to a published nanopublication that you find again. No RDF has to be
written for it: a template says what the nanopublication looks like, and you give the values in
JSON. The path uses the test instances of the network, which are there for trying things out. It
assumes that `np` is installed, as the [setup instructions](../getting-started/setup.md) describe.

**1. A key.** A nanopublication is signed with a key. Make one, unless `~/.nanopub/` has one
already (the command does not overwrite a key):

```
np mkkeys
```

This writes `~/.nanopub/id_rsa` and `~/.nanopub/id_rsa.pub`. Then say who signs with it, in the
file `~/.nanopub/profile.yaml`, with your own ORCID iD:

```yaml
orcid_id: https://orcid.org/0000-0002-1825-0097
```

**2. The values.** The template used here is "Commenting on something". `--params-of` lists the
parameters a template has:

```
np fill --params-of http://purl.org/np/RA3gQDMnYbKCTiQeiUYJYBaH6HUhz8f3HIg71itlsZDgA
```

```
Template: Commenting on something
<http://purl.org/np/RA3gQDMnYbKCTiQeiUYJYBaH6HUhz8f3HIg71itlsZDgA>

Parameters of the assertion:

  param_thing  (required)
      The URL/URI of the thing you want to comment on
      Value: an IRI, or a name for a resource that gets its IRI within the nanopublication
  param_comment  (required)
      your comment
      Value: a text, which can be long
...
```

Write the template, a value for each of the two parameters, and yourself as the creator into a
file `comment.json`:

```json
{
  "template": "http://purl.org/np/RA3gQDMnYbKCTiQeiUYJYBaH6HUhz8f3HIg71itlsZDgA",
  "param_thing": "https://example.org/my-first-thing",
  "param_comment": "This is my first comment.",
  "creator": "https://orcid.org/0000-0002-1825-0097"
}
```

**3. Fill, sign and publish.**

```
np fill -o comment.trig comment.json
np sign comment.trig
np publish --test signed.comment.trig
```

`fill` writes the nanopublication, `sign` writes the signed one to `signed.comment.trig`, and
`publish` answers with `1 nanopub published at https://test.registry.knowledgepixels.com/` and the
address of the nanopublication there. A run that publishes more than ten nanopublications does not
list their addresses. The signed nanopublication has its final URI, which ends in a code that is calculated from its content.
It is in the first line of the file:

```
@prefix this: <https://w3id.org/np/RA7Ugi4Ku8ZR5qK8GQZg6nlnO_9nRcQjeIgMYSiiXUvGM> .
```

`sign` and `publish` warn that the network does not know your key. On the test registry this
changes nothing; [below](#on-the-live-network) is what it means on the live network.

**4. Get it back.** Fetch the nanopublication from the registry by the code of its URI, and check
it:

```
np get --test -o fetched.trig RA7Ugi4Ku8ZR5qK8GQZg6nlnO_9nRcQjeIgMYSiiXUvGM
np check fetched.trig
```

```
Summary: 1 trusty with signature;
```

**5. Find it.** A query service loads what the registries have, and answers queries that are
themselves published as nanopublications. This one lists the latest nanopublications of a user,
here asked of the test query service, which has yours some seconds after it is published:

```
np query --test RA3MHN9nl1Erz9W-1HpyNp2CSJBQ2uS5vlSDLARla45w4/get-latest-nanopubs-by-user \
  -p user=https://orcid.org/0000-0002-1825-0097
```

```
"np","label","date"
"https://w3id.org/np/RA7Ugi4Ku8ZR5qK8GQZg6nlnO_9nRcQjeIgMYSiiXUvGM","Comment on: my-first-thing","2026-12-07T15:46:44.191+01:00"
```

**6. A new version.** A published nanopublication cannot be changed, but a new version can take
its place. Have the request of the first version written to a file:

```
np fill --request-of signed.comment.trig -o next.json
```

In `next.json`, change the value of `param_comment`, and add the nanopublication that the new one
supersedes, as its file:

```json
  "supersede": "signed.comment.trig",
```

Then fill, sign and publish as before:

```
np fill -o comment2.trig next.json
np sign comment2.trig
np publish --test signed.comment2.trig
```

The new nanopublication links to the first one with `npx:supersedes`, and the query of step 5 now
lists it in place of the first one. The first one is still there: `np get` returns it as before.

`supersede` takes the URI of the first version too, but `np fill` then has to retrieve it, and the
first version is on the test registry only. For the URI, give `--test` to `np fill` too, as
[Filling a Template](#filling-a-template) describes.

### On the live network

Without `--test`, the same commands use the live network. Two things
differ there:

- **Nothing can be deleted.** The registries copy from each other and keep what they have. A new
  version or a retraction is a further nanopublication that marks an earlier one as outdated; it
  does not take it away. So try on the test registry first, and publish nothing that should not
  stay public.
- **The key has to be introduced and approved.** A nanopublication counts as yours only once an
  introduction declares your key for your ORCID iD, and somebody the network already trusts has
  approved it. Until then it is published and valid, but shows as coming from an unapproved agent.
  See [Checking the key against the network](#checking-the-key-against-the-network); with
  `--strict`, `sign` and `publish` refuse a key the network does not know.

The other sections describe the commands used here in full, in particular
[Filling a Template](#filling-a-template).

## Available Commands

You can get the list of commands by typing:

```np help```

In the following list you can see the short command first, followed by the classname
implementing that command.

- check / CheckNanopub
- check-template / CheckTemplateCompliance
- fill / FillTemplate
- get / GetNanopub
- publish / PublishNanopub
- sign / SignNanopub
- mktrusty / MakeTrustyNanopub
- fix / FixTrustyNanopub
- status / NanopubStatus
- server / GetServerInfo
- mkindex / MakeIndex
- mkkeys / MakeKeys
- html / Nanopub2Html
- now / TimestampNow
- op / Run
- setting / ShowSetting
- query / RunQuery
- udtime / TimestampUpdater
- strip / StripDown
- shacl / ShaclValidator
- rocrate / RoCrateImporter
- aida / AidaIri

Some commands are grouped as subcommands of the `op` command. You can list those by running:
```np op help```

- filter / Filter
- extract / Extract
- gml / Gml
- fingerprint / Fingerprint
- topic / Topic
- reuse / Reuse
- count / Count
- decontext / Decontextualize
- union / Union
- ireuse / IndexReuse
- exportjson / ExportJson
- namespaces / Namespaces
- aggregate / Aggregate
- import / Import
- create / Create
- build / Build
- tar / Tar

To get the usage of a command and its options, give it `--help`. E.g.

```np check --help```

will output:

```
Usage: np check [options] input-nanopubs

  Options:
    --help
      Show this usage text and exit
    -n, --network
      Also check against the network: a new version against the one it
      supersedes, the template links, and governance by a space
      Default: false
    -s
      Load nanopubs from given SPARQL endpoint
    -v
      Verbose
      Default: false
```

This works for the subcommands of `op` too, as in `np op filter --help`. The usage text goes to
standard output, and the exit status is 0. The same holds for the lists of commands that
`np help`, `np --help`, `np op help` and `np op --help` print.

## Log Output

A command writes its results to standard output, and its warnings and errors to standard error.
Log lines about what it is doing, such as the number of registries it uses, are not shown. To see
them, set the environment variable `NANOPUB_LOG_LEVEL` to `info` or `debug`:

```NANOPUB_LOG_LEVEL=info np get RA...```

The other levels are `trace`, `warn` (the default), `error` and `off`.

## Keys and Profile

Some commands use the keys in `~/.nanopub/`. To generate the key pair use:

```np mkkeys```

The command `sign` takes a profile file in yaml format:

#### profile.yaml

```yaml
orcid_id: https://orcid.org/0009-0008-3635-347X
public_key: /Users/name/.nanopub/id_rsa.pub
private_key: /Users/name/.nanopub/id_rsa
```

`orcid_id` is the IRI of the signer. It is typically an ORCID IRI, and it can be any other IRI.

With `-s`, `mkkeys` writes the profile file too, so that it need not be written by hand:

```np mkkeys -s https://orcid.org/0009-0008-3635-347X```

The profile goes to `~/.nanopub/profile.yaml`, or to the file given with `--profile`. To make a
key and a profile for another signer, name both files:

```np mkkeys -f keys/alice -s https://example.org/people/alice --profile alice.yaml```

The profile names the key files by their full paths, so it can be used from any folder, as in
`np sign --profile alice.yaml`. A profile file that exists is not written over, and no key files
are made then.

### Checking the key against the network

Signing with a key that no introduction declares for your ORCID produces a nanopublication that is
cryptographically valid and publishes normally, but that nobody can attribute to you: the registry
has nothing tying the key to the person, so it shows up under an unapproved agent. A nanopublication
cannot be edited afterwards, so the only remedy is publishing it again under a declared key and
retracting the first.

`sign` and `publish` therefore ask the network about the key first, and warn:

```text
WARNING: https://orcid.org/0000-... is introduced on the network, but by a different key than the
one about to sign. Nanopublications signed with this key cannot be attributed, and will show as
coming from an unapproved agent. Publish an introduction declaring this key, or sign with the
declared one.
```

An introduction counts only when it is signed by one of the keys it declares. The first
introduction of a signer is signed with the key it declares; one adding a further key is signed with
a key the signer already has, and restates that key alongside the new one. An introduction that
anyone could have published for somebody else declares no key it is signed with, so it establishes
nothing and the warning still comes.

#### `--strict`

Refuse rather than warn:

```bash
np sign --strict nanopub.trig
np publish --strict signed.nanopub.trig
```

| Command | `--strict` | Without it |
| --- | --- | --- |
| `sign` | Signs nothing, and exits with an error naming the problem | Warns on stderr and signs anyway |
| `publish` | Leaves the offending nanopublication unpublished, and carries on with the rest | Warns and publishes anyway |

On `publish` the flag is not new: it already refused nanopublications that fail verification, and it
now covers the signing-key check as well.

The check reads the network, so it fails open: when the query service cannot be reached, nothing is
reported and signing goes ahead. `--strict` does not turn an unreachable service into a refusal, on
the grounds that a check which could not be made is not evidence of a problem.

## Checking against the Network

```np check --network my-nanopub.trig```

Some mistakes leave a nanopublication valid, so that it signs and publishes, and still keep it
from doing what it is meant to do. They only show against other nanopublications. With
`--network` (or `-n`), `np check` also looks for these:

- **A new version that gives its resource a new IRI.** A nanopublication that supersedes another
  has to introduce the same resources again, under the same IRIs. Written with the prefix of the
  new nanopublication, an IRI changes with the trusty URI, and each version introduces a resource
  of its own. Write the IRI of the earlier version in full, in the assertion and with
  `npx:introduces`. For a query this is a note, as a query is specific to its version; it should
  then be declared with `npx:embeds`. It is a note too for a nanopublication that introduces its
  own assertion, as a template in the old shape does.
- **A template link of the wrong kind.** `nt:wasCreatedFromTemplate` has to name an assertion
  template, `nt:wasCreatedFromProvenanceTemplate` a provenance template, and
  `nt:wasCreatedFromPubinfoTemplate` a publication info template.
- **A new version signed with another key.** A nanopublication takes the place of the one it
  supersedes only if it is signed with the same key, unless a space governs it.
- **Governance without effect.** A definition that names a space with `gen:governedBy` is governed
  by it only if the space maintains what the definition is a version of (`dct:isVersionOf`), and
  the nanopublication declares the definition with `npx:embeds`.

The first three are errors, the last is a note:

```
CHECK AGAINST THE NETWORK FAILED: https://w3id.org/np/RA...
- ERROR: The superseded nanopublication <https://w3id.org/np/RA...> introduces <.../thing>, and this version introduces <.../thing> instead, which is another resource. ...
```

The exit status is 1 if there is an error. What could not be checked, because a nanopublication
could not be retrieved or no query service answered, is a note and never an error. A
nanopublication that is not signed yet is checked too, apart from its key.

Whether a nanopublication is what its templates describe is another check: `np check-template`.

## Template Compliance

```
Usage: np check-template [options] input-nanopubs
  Options:
    --help
      Show this usage text and exit
    -t
      File with a template nanopub to use instead of retrieving it; can be
      given several times
    -v
      Verbose: also show the templates checked against
```

The command checks whether nanopublications are what filling in the templates they name would
give. A nanopublication names its templates in its publication info, with
`nt:wasCreatedFromTemplate` for the assertion, `nt:wasCreatedFromProvenanceTemplate` for the
provenance, and `nt:wasCreatedFromPubinfoTemplate` for the publication info. The files can hold
one or several nanopublications, signed or not, so the check can be made before signing and
publishing.

For each nanopublication the command prints `COMPLIES` or `DOES NOT COMPLY`, followed by its
findings:

- An **error** is a statement of a template that is not optional and has no triples, a triple of
  the assertion or the provenance that belongs to no statement, a value that breaks a constraint
  of its placeholder, a template that cannot be retrieved or is for another graph, or a type the
  assertion template sets that the nanopublication lacks.
- A **warning** does not keep the nanopublication from complying: a triple of the publication
  info that no template has a statement for, a graph that no template is named for (it is not
  checked), an introduced or embedded resource that the publication info does not declare, or a
  value under a name the nanopublication keeps for one of its own parts, such as `assertion`.

The exit status is 1 if a nanopublication has an error or a file cannot be read.

The templates are retrieved from the nanopublication network, at exactly the versions named. To
check against a template that is not published yet, give its file with `-t`:

```np check-template -t my-template-signed.trig my-nanopub.trig```

## Filling a Template

```
Usage: np fill [options] requests
  Options:
    --help
      Show this usage text and exit
    --import-space
      The space whose short names can be used for templates, such as
      evidence-item: its IRI, or its path after https://w3id.org/spaces/.
      Overrides 'import-space' of the request; the profile can give a default
      as import_space
    --names-of
      Print the short names that a space gives to templates instead of filling
      a request: the IRI of the space, or its path after
      https://w3id.org/spaces/
    --params-of
      Print the parameters of a template instead of filling one, and a request
      to fill in: the URI of the template, or a file that holds it
    --profile
      Profile file for the creator IRI if neither -c nor the request gives
      one, and with --sign for the signer IRI and the key files; defaults to
      ~/.nanopub/profile.yaml
    --request-of
      Print the request of an existing nanopub instead of filling one: its
      URI, or a file that holds it
    --sign
      Sign the nanopubs, as the sign command does
    --test
      Retrieve nanopubs from the test registry
      (https://test.registry.knowledgepixels.com/) too; it is asked after the
      default registries or those of -u
      Default: false
    -c
      The IRI of the creator, typically an ORCID IRI; overrides the one of the
      request
    -k
      With --sign: path and file name of key files, instead of those of the
      profile
    -o
      Output file; standard output if not given. With --sign, the URI of each 
      nanopub that is written to the file is printed
    -s
      With --sign: the IRI of the signer, instead of the one of the profile
    -t
      File with nanopubs to use instead of retrieving them: a template that is
      not published yet, or the nanopub named by supersede, override or
      derive; can be given several times
    -u
      Registry URL to retrieve templates and other nanopubs from, instead of
      the default registries; can be given several times
```

The command makes a nanopublication from templates and the values of their placeholders, as the
publishing form of Nanodash does. The nanopublication is not signed: sign and publish it with
`np sign` and `np publish`. With `--sign`, the command signs it too, with the key and the signer
that `np sign` would take: those of the profile, or those given with `-k` and `-s`.

```
np fill --sign -o my-query.signed.trig request.json
```

With `--sign` and `-o`, the command prints the URI of each nanopublication that it wrote to the
file, one on each line.

A request has the parameters of a link to the publishing form of Nanodash. It is given as such a
link or its query string, or as a JSON object with the parameters as its members, or as the name
of a file that holds one of these:

```
np fill -o my-query.trig request.json
np fill 'https://nanodash.example.org/publish?template=https://w3id.org/np/RA...&param_name=Example'
```

```json
{
  "template": "https://w3id.org/np/RAEFAt-QcFK0ZhqfvlsmS10BnzGJA0xwOICZXkO-ai87k",
  "param_query": "get-things",
  "param_title": "Get things",
  "param_description": "Returns three things.",
  "param_endpoint": "https://w3id.org/np/l/nanopub-query-1.1/repo/full",
  "param_license": "http://www.apache.org/licenses/LICENSE-2.0",
  "param_sparql": "select * where { ?s ?p ?o } limit 3",
  "creator": "https://orcid.org/0000-0000-0000-0000"
}
```

| Parameter | Meaning |
| --- | --- |
| `template` | The template of the assertion: one of its versions, or its version-independent IRI, for its latest version. See [below](#which-version-of-a-template-is-used). |
| `import-space` | The space whose short names can be used for templates in place of their IRIs. See [below](#short-names-of-templates). |
| `template-version` | `latest` to use the latest version of the assertion template in place of the version that `template` names. |
| `param_<name>` | The value of the placeholder of that name. A placeholder that has a value of its own in each repetition of a statement takes `param_<name>` for the first, `param_<name>__1` for the second, and so on. An empty value keeps the default value of the template from being taken. |
| `param_<name>__lang` | The language tag of the value, where the placeholder leaves the language open. |
| `param_<name>__datatype` | The datatype of the value, as a full IRI or as `xsd:…`, where the placeholder lists several (`nt:hasDatatype` given more than once) and takes a literal of any of them. Without it, the value gets `xsd:string` if that is among them, and otherwise the first of them in the order of their IRIs. |
| `param_<name>__label` | The label of the value, where the value is an IRI: what the IRI is called where it comes from, such as the title of a work. See below. |
| `param_<name>__aida` | In place of `param_<name>`: a sentence, for a value that is the IRI of that sentence in the AIDA scheme, which is `http://purl.org/aida/` followed by the encoded sentence. The sentence ends with a full stop. A form does not know this parameter, and a request printed with `--request-of` gives the IRI as `param_<name>`. `np aida` prints the IRI of a sentence, and `np aida -d` the sentence of an IRI. |
| `prtemplate`, `prparam_<name>` | The template of the provenance and the values for it. Without one, the default provenance template of the assertion template is used, or else "Attributed to myself/others". |
| `pitemplate1`, `piparam1_<name>` | A template of the publication info and the values for it; further ones with 2, 3 and so on. The templates for the creator and the license (CC BY 4.0 unless a value is given) are used in any case, as are those the assertion template requires. |
| `supersede` | The nanopublication the new one is a new version of: its URI, or a file that holds it. It is linked with `npx:supersedes`, and the resources it introduces and its root definition are kept. |
| `override` | The nanopublication the new one is another definition of, given in the same way. It is linked with `prov:wasDerivedFrom`, and the resources it introduces and its root definition are kept. |
| `derive` | The nanopublication the new one is derived from, given in the same way. It is linked with `prov:wasDerivedFrom`; nothing is kept. |
| `target-namespace` | The namespace the nanopublication gets its URI in, instead of `https://w3id.org/np/`. |
| `creator`, `creator-name` | The creator, whom a form takes from the person logged in. Without one, the `orcid_id` of the profile is taken. |
| `space`, `namespace` | What `~~SPACE~~` and `~~NAMESPACE~~` stand for in the prefixes of a template, which a form takes from the page it is opened on. |

The value of a placeholder is written as it would be typed into the form: an IRI in full, a name
that is minted within the nanopublication or put after the prefix of the placeholder, or the text
of a literal.

To see which parameters a template takes, have them printed:

```
np fill --params-of https://w3id.org/np/RAEFAt-QcFK0ZhqfvlsmS10BnzGJA0xwOICZXkO-ai87k
```

```
Template: Defining a grlc query
<https://w3id.org/np/RAEFAt-QcFK0ZhqfvlsmS10BnzGJA0xwOICZXkO-ai87k>

Parameters of the assertion:

  param_query  (required)
      short ID for query, used as URI suffix
      Value: a name for a resource, which gets its IRI within the nanopublication
  param_title  (required)
      title of the query
      Value: a text
  ...
  param_endpoint  (optional; default: https://w3id.org/np/l/nanopub-query-1.1/repo/full)
      endpoint URL
      Value: an IRI
  ...
```

For each placeholder that takes a value, this gives the name of the parameter, whether a value
has to be given, the default value, the label of the placeholder, and what the text of a value
stands for. A parameter is required if its placeholder stands in a statement that is not optional
and has no default value. A parameter of a statement that can be repeated takes further values as
`param_<name>__1`, `param_<name>__2` and so on. For a placeholder whose value is chosen from a
list, the values are listed with their labels. The parameters of the templates that are used
along with the template follow: those of its provenance template, and those of the publication
info templates that every nanopublication gets.

At the end comes a request to fill in: a JSON object with the template and its parameters, each
with its default value or else an empty text. With `-o`, the request is written to that file
instead:

```
np fill --params-of https://w3id.org/np/RA... -o request.json
# give the values in request.json
np fill -o my-nanopub.trig request.json
```

A parameter that is left empty has no value. The template can also be given as a file, for
one that is not published yet; a template for the provenance or the publication info is described
without a request to fill in.

The label of a nanopublication is made from the label pattern of its template, such as
`${argument} opposes ${claim}`. The value of a placeholder that is an IRI stands there with its
label, if the template or the request gives one, and otherwise with the last part of the IRI.
`param_<name>__label` gives the label for the value of `param_<name>`:

```json
{
  "param_claim": "https://w3id.org/np/RA.../claim",
  "param_claim__label": "Cats are mammals"
}
```

Where the placeholder is one whose value a form looks up at a source the template names (a guided
choice), the publication info also states the label with `nt:hasLabelFromApi`, as the form does
with the label it found there. The command itself looks no labels up. A request printed with
`--request-of` has the labels that the nanopublication states in this way.

Unlike the form, the command reads no values from the nanopublication named by `supersede`,
`override` or `derive`: all values have to be given. Parameters that would have the form read
values from elsewhere, such as `use`, are refused.

To make a new version of a nanopublication, have its request printed, change it, and add the
`supersede` parameter:

```
np fill --request-of https://w3id.org/np/RA... > request.json
# change values in request.json, and add:  "supersede": "https://w3id.org/np/RA..."
np fill -o new-version.trig request.json
```

The request is read out of the way the nanopublication matches its templates. It has the
templates the nanopublication names, the values of their placeholders, and its creator, but not
a link the nanopublication itself has to an earlier version, nor what a publication info template
marked as transient gives, which is about that nanopublication alone. A template for statements
written by hand gets only what the other templates leave, and nothing of what a fill writes by
itself, such as the creation time.

A nanopublication that does not comply with its templates has no request; the command then
lists what `np check-template` finds. Warnings are printed to standard error: those of that
check, which can point to content the templates say nothing about and which is therefore not in
the request, and the problems of the request if it cannot be filled as a new version as it is.

Nothing is written if something is wrong with a request. The command then lists all it found,
and the exit status is 1:

```
CANNOT FILL: request.json
- The statement st1 of the assertion template lacks a value for 'param_title' (title of the query)
- No placeholder of the assertion template answers to 'param_titel'; its placeholders are: description, endpoint, license, query, sparql, title
```

### Which version of a template is used

A template is named by one of its versions, or by its version-independent IRI:

- **A version** is named by the IRI of its template node (`https://w3id.org/np/RA.../template`),
  or by the URI of its nanopublication. The template is used at exactly that version, also if
  there is a later one.
- **The version-independent IRI** is what the versions of a template say they are versions of
  (`dct:isVersionOf` on the template node). The template is used at its latest version. That is
  the version the publishing form of Nanodash moves to: the latest one by a member of the space
  that governs the template (`gen:governedBy`), or else the last one in the chain of versions
  that supersede each other.

This holds for `template`, `prtemplate` and `pitemplate1`, `pitemplate2` and so on. For the
assertion template, `"template-version": "latest"` gives the latest version also where `template`
names a version.

The nanopublication names the versions it was made from (`nt:wasCreatedFromTemplate`,
`nt:wasCreatedFromProvenanceTemplate`, `nt:wasCreatedFromPubinfoTemplate`). Where the command
looked up the latest version, it also prints to standard error which one it used:

```
Template <https://w3id.org/np/RApQ.../templateKind>: its latest version is used, <https://w3id.org/np/RAuU.../template>
```

`np fill --params-of` describes the latest version in the same way if it is given a
version-independent IRI, and keeps that IRI in the request to fill in.

The latest version is looked up at the query services of the network, starting from the version
in the nanopublication that the IRI is in. This has three consequences:

- A version-independent IRI has to have the artifact code of the nanopublication of one of the
  versions, as in `https://w3id.org/np/RA.../templateKind`. One without an artifact code is
  refused: name a version instead, with `template-version` if it is the assertion template.
- If the lookup fails, because the query services cannot be reached or a version along the way
  cannot be retrieved, nothing is made. No other version is used in its place.
- A version that the query services know nothing later for is the latest one. This is also so
  for a template that they do not know at all, such as one given with `-t`.

An IRI that is neither a version nor the version-independent IRI of the template in its
nanopublication is refused.

The environment variable `NANOPUB_QUERY_INSTANCES` sets the query services that are asked: a
list of URLs separated by spaces.

### Short names of templates

A space can give a template a short name, such as `evidence-item`. A request that imports the
space can name the template by that name in place of its IRI:

```json
{
  "import-space": "https://w3id.org/spaces/example",
  "template": "evidence-item",
  "param_claim": "https://example.org/claim"
}
```

A short name has lowercase letters, digits and single hyphens, starts with a letter, and has at
most 40 characters. So it cannot be taken for an IRI, a path or a file. It can be given for
`template`, `prtemplate` and `pitemplate1`, `pitemplate2` and so on.

- **The space** is given by its IRI, or by its path after `https://w3id.org/spaces/`. It is taken
  from `--import-space`, or else from `import-space` of the request, or else from
  `import_space` in the profile. Importing a space only makes its names known. Nothing of the
  space is copied.
- **Who gives a name.** A space gives a name (`gen:hasShortName`) in the nanopublication that
  lists the template as one of its maintained resources, or in the one that pins the template to
  the space. Only what the admins and maintainers of the space publish counts.
- **Which version is used.** A name of a maintained template stands for its version-independent
  IRI, so its latest version is used, as [above](#which-version-of-a-template-is-used). A name on
  a pin stands for what is pinned, which is usually one version.
- **A name of two templates is an error.** The command does not choose between them.

The nanopublication names its templates by their IRIs, as for any other request. The command
prints to standard error what a name stands for:

```
Template 'evidence-item' of the space <https://w3id.org/spaces/example>: <https://w3id.org/np/RA.../evidence-item>
```

`--names-of` lists the short names of a space, and `--params-of` takes a short name too:

```
np fill --names-of example
np fill --import-space example --params-of evidence-item
```

### Short names of queries

A space can give a short name to a query too, in the nanopublication that pins the query to the
space. `np query` then takes the name in place of the ID of the query:

```
np query --import-space example find-things -p text=example
```

The space is taken from `--import-space`, or else from `import_space` in the profile. The name
stands for the query that is pinned, which is one version of a query. With `-v`, the command
prints to standard error which query it runs, so the answer on standard output is not changed:

```
Query 'find-things' of the space <https://w3id.org/spaces/example>: RA.../find-things
```

A query that is named this way can ask about the space itself. If it requires a parameter
`space` that takes an IRI, and `-p` gives none, the imported space is used:

```
np query --import-space example named-things
```

With `-v`, the command says so on standard error:

```
Parameter 'space' is not given: the imported space <https://w3id.org/spaces/example> is used
```

A value given as `-p space=...` is kept. An optional parameter `space` is not filled, and neither
is one of a query that is given by its ID.

`np query --names-of example` lists the short names that a space gives to queries. The names of
templates and the names of queries are separate lists.

With `--test`, a short name is looked up on the test query service first. If the test query
service knows no such name of the space, the name is looked up on the default query services, and
the query is still run on the test query service. A space that is defined on the live network
only can therefore name a query that is run over the nanopublications of the test network:

```
np query --test --import-space example find-things -p text=example
```

With `-v`, the command says on standard error when it asks the default query services for a name.
`--names-of` works the same way: it lists the names that the test query service knows, or else
those that the default query services know.

### Parameters of a query

`np query` retrieves the query to see which parameters it has. If a required parameter has no
value, the command asks no query service and says what is missing:

```
The query RA.../find-things requires the parameter 'text': give it as -p text=...
Parameters of the query: limit (optional), text (required)
```

A query that cannot be retrieved, such as one that only a local registry has, is run with the
parameters as given.

### Where the nanopublications come from

The templates are retrieved from the nanopublication network. To use a template that is not
published yet, give its file with `-t`.

The nanopublication named by `supersede`, `override` or `derive` is retrieved too, so by its URI
it is only found if it is published on the registries that are asked. For one that is signed but
not published yet, give the signed file: as the value of the parameter, or with `-t` and the URI
as the value. A file name is taken from the directory the command is run in.

```
# in request.json:  "supersede": "first-version.signed.trig"
np fill -o new-version.trig request.json
```

For a nanopublication that is on the test registry, give `--test`. The test registry
(`https://test.registry.knowledgepixels.com/`) is then asked too, after the default ones, which
have the templates:

```
np fill --test request.json
```

For a nanopublication that is on other registries, name them with `-u`. They are asked in place of
the default ones, also for the templates, so name a registry that has the templates as well:

```
np fill -u https://registry.example.org/ -u https://registry.knowledgepixels.com/ request.json
```

`np get` and `np publish` take `--test` and `-u` too. `np get --test` asks the test registry in
place of the default ones, and `np publish --test` publishes to the test registry. The
environment variable `NANOPUB_REGISTRY_INSTANCES` sets the registries for all commands: a list of
URLs separated by spaces, which replaces the default registries.

`NANOPUB_QUERY_INSTANCES` does the same for the query services that `np query` asks. `np query
--test` asks the test query service (`https://test.query.knowledgepixels.com/`), as in step 5 of
[A First Nanopublication](#a-first-nanopublication). Code that uses the library can set both
as system properties instead, `nanopub.registry.instances` and `nanopub.query.instances`, which
take precedence over the environment variables.

## Shacl Validation

```
Usage: java -jar nanopub.jar shacl [options]
  Options:
  * -n
      nanopub-to-be-validated
  * -s
      SHACL shape file
```

The command takes two files in the .trig format, the nanopublication and the SHACL *specification* or
*shape* file. This shape-file corresponds to the profile in handle-based FDOs. 
