import { check, group } from "k6";
import http from "k6/http";
import { Rate } from "k6/metrics";

export let errorRate = new Rate("errors");

export let options = {
    hosts: {
        "wyrimaps.net": `${__ENV.IMAGE_IP}`,
        "www.wyrimaps.net": `${__ENV.IMAGE_IP}`,
        "bbc.co.uk": `${__ENV.IMAGE_IP}`,
        "www.bbc.co.uk": `${__ENV.IMAGE_IP}`,
    },
    maxRedirects: 0,
    thresholds: {
        "errors": ["rate==0"],
    }
};

export default function() {
    group("wyrihaximus.net", function() {
        let res = http.get("http://www.wyrimaps.net:7132/wow");
        let result = check(res, {
            "is status 301": (r) => r.status === 301,
            "location header is set": (r) => r.headers.Location !== undefined,
            "location header is set with correct value": (r) => r.headers.Location === "https://wyrimaps.net:7132/wow",
        });
        errorRate.add(!result);
    });
    group("bbc.co.uk", function() {
        let res = http.get("http://bbc.co.uk:7132/article?gastvrouw=bbc.co.uk");
        let result = check(res, {
            "is status 301": (r) => r.status === 301,
            "location header is set": (r) => r.headers.Location !== undefined,
            "location header is set with correct value": (r) => r.headers.Location === "https://www.bbc.co.uk:7132/article?gastvrouw=bbc.co.uk",
        });
        errorRate.add(!result);
    });
    group("localhost", function() {
        let res = http.get(`http://${__ENV.IMAGE_IP}:7132/`);
        let result = check(res, {
            "is status 301": (r) => r.status === 301,
            "location header is set": (r) => r.headers.Location !== undefined,
            "location header is set with correct value": (r) => r.headers.Location === "https://blog.wyrihaximus.net/",
        });
        errorRate.add(!result);
    });
    group("path and query are kept for every method", function() {
        let res = http.post("http://bbc.co.uk:7132/a%20b/c?d=e%26f&g=h", "body");
        let result = check(res, {
            "is status 301": (r) => r.status === 301,
            "location header is set": (r) => r.headers.Location !== undefined,
            "location header is set with correct value": (r) => r.headers.Location === "https://www.bbc.co.uk:7132/a%20b/c?d=e%26f&g=h",
        });
        errorRate.add(!result);
    });
};
