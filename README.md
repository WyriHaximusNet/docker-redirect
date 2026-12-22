# docker redirect image

[![Github Actions](https://github.com/WyriHaximusNet/docker-redirect/workflows/Continuous%20Integration/badge.svg)](https://github.com/wyrihaximusnet/docker-redirect/actions)
[![Docker hub](https://img.shields.io/badge/Docker%20Hub-00a5c9.svg?logo=docker&style=flat&color=00a5c9&labelColor=00a5c9&logoColor=white)](https://hub.docker.com/r/wyrihaximusnet/redirect/)
[![Docker hub](https://img.shields.io/docker/pulls/wyrihaximusnet/redirect.svg?color=00a5c9&labelColor=03566a)](https://hub.docker.com/r/wyrihaximusnet/redirect/)
[![Docker hub](https://img.shields.io/docker/image-size/wyrihaximusnet/redirect/random.svg?color=00a5c9&labelColor=03566a)](https://hub.docker.com/r/wyrihaximusnet/redirect/)
[![Buy Phil a tree](https://img.shields.io/badge/Buy%20Phil%20a%20tree-%F0%9F%8C%B3-lightgreen)](https://ecologi.com/philsturgeon)

Docker image running an HTTP server that redirects all incoming requests based on its given configuration.

## Why

To improve my personal knowledge of programming languages I build the same HTTP server, one that redirects incoming 
requests according to the given config, in different languages. The plan was a new language every month of 2020. That 
became two, and in 2026 Java joined them.

As I'm moving my personal projects onto kubernetes I needed a way to redirect `DOMAIN.TLD` to `www.DOMAIN.TLD`. Now 
kubernetes already has support for this through [nginx.ingress.kubernetes.io/from-to-www-redirect](https://kubernetes.github.io/ingress-nginx/user-guide/nginx-configuration/annotations/#redirect-fromto-www). 
But since this is such a small isolated feature it's perfect to try out new languages in and maybe go beyond this in 
some of them. After all this is a learning exercise for me. One with strict tests set up using [k6](https://k6.io/) to 
ensure the same behavior across languages, see [Tests](#tests).

## Provided tags

* `random` - Each time the images are built one of the images below is picked at random.
* `reactphp` - Using [ReactPHP](https://reactphp.org/) (January 2020)
* `nodejs` - Using [Node.js](https://nodejs.org/en/) (February 2020)
* `springboot` - Using [Spring Boot](https://spring.io/projects/spring-boot) with WebFlux on Java 25 (December 2026)

## Configuration

These images come with 3 mandatory configuration options:
* `defaultFallbackTarget` - Requests not matching other rules will be redirected here
* `buildin.wwwToNonWww` - Redirects `www.DOMAIN.TLD` to `DOMAIN.TLD`; mutually exclusive with `buildin.nonWwwToWww` 
* `buildin.nonWwwToWww` - Redirects `DOMAIN.TLD` to `www.DOMAIN.TLD`; mutually exclusive with `buildin.wwwToNonWww`

There are also two optional configuration options for custom hostname based redirection, and HTTPS enforcement:
* `hosts` - from -> to based key value mapping
* `enforceHttps` - boolean for enforcing redirecting to HTTPS or not, defaults to false 

Full configuration example:

```yaml
defaultFallbackTarget: https://blog.wyrihaximus.net/
enforceHttps: true
buildin:
  wwwToNonWww: false
  nonWwwToWww: true
hosts:
  ceesjankiewiet.nl: wyrihaximus.net
  wyrimaps.com: wyrimaps.net
```

Keep in mind that the configuration options are executed in the following order:
1. `hosts`
2. `buildin.wwwToNonWww` or `buildin.nonWwwToWww`
3. `defaultFallbackTarget`

The path and query are kept for the first two, the fallback always goes to exactly the configured URL. The 
`buildin` rules skip IP addresses, and requests without a `Host` header go to the fallback. Every redirect is a `301`, whatever the HTTP method.

Only the `Host` header decides where a request goes, `X-Forwarded-*` and `Forwarded` headers are ignored. Behind a proxy 
that ends TLS, like most Kubernetes ingresses, requests arrive as plain HTTP, so set `enforceHttps: true` to keep 
clients on HTTPS.

## Usage

The image can be started from the command line with the following command:

```bash
docker run -d --rm -v /path/to/config.yaml:/etc/redirect/config.yaml wyrihaximusnet/redirect:random
```

Once started the HTTP server is available at port `7132` for requests.

## Ports

These docker images expose two ports:

* `7132` - The world facing HTTP server doing the redirects.
* `7133` - Internal metrics server.

Neither server looks at the path, each always serves what it's built to serve.

## Metrics

These images export the following metric in [`Prometheus`](https://prometheus.io/) format:

* `http_requests_total` - The total amount of requests made, this metric comes with the following tags: `fromHost` (the host the request is made to), `method` (the HTTP method used to make the request), and `toHost` (the host the client is redirected to).

Different images may export different additional metrics but the one above and its tags are guaranteed to be in all images.

## Tests

The tests describe what a redirect server has to do, not how, so every image has to pass the same ones:

* [`tests/rules`](tests/rules) holds a directory per rule, each with a configuration, a k6 script for the redirects, and 
one for the metrics.
* [`tests/run.sh`](tests/run.sh) starts an image with each of those configurations and runs the scripts against it. It 
also checks that odd requests (no `Host`, a broken `Host`) don't take the server down, that unencoded `| { }`, a lone 
`%` and a 6000 character URL still get a `301`, and that it stops when asked to.

CI runs that script for every image, rule, and processor architecture. To run it locally you only need Docker, `curl`, 
and `nc`:

```bash
tests/run.sh nodejs                  # build one image and run every rule
tests/run.sh nodejs customHosts      # only one rule
tests/run.sh all                     # everything
```

The `springboot` image also has JUnit tests in [`images/springboot/src/test`](images/springboot/src/test). They run 
while its image builds, or on their own with `./gradlew test` in `images/springboot` (needs a JDK 25).

### Adding a language

Create `images/LANGUAGE` with a `Dockerfile` that listens on both [ports](#ports) and reads `/etc/redirect/config.yaml`, 
and keep going until `tests/run.sh LANGUAGE` passes. CI picks up the new directory by itself and publishes it as the 
`LANGUAGE` tag, so add it to [Provided tags](#provided-tags).

## License

You're free to use this docker image as it's provided under the MIT license, but if it makes it to your production 
environment I would highly appreciate you buying the world a tree. It’s now common knowledge that one of the best tools 
to tackle the climate crisis and keep our temperatures from rising above 1.5C is to 
<a href="https://www.bbc.co.uk/news/science-environment-48870920">plant trees</a>. If you contribute to my forest 
you’ll be creating employment for local families and restoring wildlife habitats. As I don't have my own offset earth 
forrest you can buy trees at for Phil's forest here [ecologi.com/philsturgeon](https://ecologi.com/philsturgeon).
