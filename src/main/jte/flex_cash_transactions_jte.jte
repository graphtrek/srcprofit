@import co.grtk.srcprofit.dto.FlexCashTransactionDto
@import java.util.List
@param List<FlexCashTransactionDto> cashTransactions


<div class="pagetitle">
    <h1>FLEX Cash Transactions</h1>
    <nav>
        <ol class="breadcrumb">
            <li class="breadcrumb-item"><a href="/">Home</a></li>
            <li class="breadcrumb-item active">FLEX Cash Transactions</li>
        </ol>
    </nav>
</div><!-- End Page Title -->

<section class="section dashboard">
    <div class="row">

        <!-- Left side columns -->
        <div class="col-lg-12">
            <div class="row">

                <!-- DataTable -->
                <div class="col-12">
                    <div class="card recent-sales overflow-auto">

                        <div class="card-body">
                            <h5 class="card-title">Cash Transactions<span></span></h5>

                            <table id="datatable" class="table table-striped">
                                <thead>
                                <tr>
                                    <th scope="col">Report Date</th>
                                    <th scope="col">Type</th>
                                    <th scope="col">Amount</th>
                                    <th scope="col">Currency</th>
                                    <th scope="col">Description</th>
                                    <th scope="col">Symbol</th>
                                </tr>
                                </thead>
                                <tbody>
                                @for(var txn : cashTransactions)
                                    <tr style="cursor: pointer;">
                                        <td>${txn.getReportDateStr()}</td>
                                        <td>${txn.getType()}</td>
                                        <td class="currency-usd-int">${txn.getAmount()}</td>
                                        <td>${txn.getCurrency()}</td>
                                        <td>${txn.getDescription()}</td>
                                        <td>${txn.getSymbol()}</td>
                                    </tr>
                                @endfor
                                </tbody>
                                <tfoot>
                                <tr>
                                    <th></th>
                                    <th class="text-end">Total:</th>
                                    <th></th>
                                    <th></th>
                                    <th></th>
                                    <th></th>
                                </tr>
                                </tfoot>
                            </table>

                        </div>

                    </div>
                </div>
                <!-- End DataTable -->

            </div>
        </div><!-- End Left side columns -->

    </div>
</section>

<script>
    $( document ).ready(function() {
        console.log( "FLEX Cash Transactions page ready!" );

        const currencyFormatter0 = new Intl.NumberFormat('en-US', {
            style: 'currency',
            currency: 'USD',
            maximumFractionDigits: 0
        });

        $('.currency-usd-int').each(function () {
            $(this).text(currencyFormatter0.format($(this).text()));
        });

        function datatable() {
            console.log('datatable init');

            const table = new DataTable('#datatable', {
                perPageSelect: [5, 10, 15, ["All", -1]],
                pageLength: -1,
                order: [[0, 'desc']], // Report Date column, descending (most recent first)
                footerCallback: function (row, data, start, end, display) {
                    var api = this.api();

                    var floatVal = function (i) {
                        if (typeof i === 'string') {
                            return parseFloat(i.replace(/[,$]/g, '')) || 0;
                        }
                        return typeof i === 'number' ? i : 0;
                    };

                    var amountTotal = api.column(2, {page: 'current', search: 'applied'})
                        .data()
                        .reduce(function (a, b) {
                            return floatVal(a) + floatVal(b);
                        }, 0);

                    // var formatCurrency = function(value) {
                    //     return new Intl.NumberFormat('en-US', {
                    //         style: 'currency',
                    //         currency: 'USD',
                    //         maximumFractionDigits: 2
                    //     }).format(value);
                    // };
                    // Format currency values as integers (for CostBase and P&L)
                    var formatCurrencyInt = function(value) {
                        return new Intl.NumberFormat('en-US', {
                            style: 'currency',
                            currency: 'USD',
                            maximumFractionDigits: 0
                        }).format(value);
                    };
                    $(api.column(2).footer()).html('<strong>' + formatCurrencyInt(amountTotal) + '</strong>');
                }
            });

            $('#datatable tbody').on( 'mouseenter', 'tr', function (e) {
                $(e.target).closest('tbody').children('tr').children('td').removeClass( 'highlight_row' );
                $(e.target).closest('tr').children('td:gt(1)').addClass( 'highlight_row' );
            });
        }

        datatable();
    });
</script>
